import http from 'k6/http';
import ws from 'k6/ws';
import exec from 'k6/execution';
import { check } from 'k6';
import { Counter, Rate } from 'k6/metrics';

const config = buildConfig();

const overviewApiSuccess = new Rate('overview_api_success');
const locationApiSuccess = new Rate('location_api_success');
const wsSessionSuccess = new Rate('ws_session_success');
const wsConnectionsOpened = new Counter('ws_connections_opened');
const wsConnectionsClosed = new Counter('ws_connections_closed');
const wsErrors = new Counter('ws_errors');
const wsMessagesReceived = new Counter('ws_messages_received');
const wsVehicleUpdateMessages = new Counter('ws_vehicle_update_messages');

export const options = {
  scenarios: buildScenarios(config),
  thresholds: buildThresholds(config),
  summaryTrendStats: ['avg', 'min', 'med', 'p(90)', 'p(95)', 'p(99)', 'max'],
};

export function setup() {
  ensureBackendReady(config.baseUrl, config.requestTimeout);

  let driverToken = config.driverToken;
  let tokenSource = 'provided-token';
  if (!driverToken && config.locationEnabled) {
    driverToken = loginDriver(config.baseUrl, config.vehicleId, config.requestTimeout);
    tokenSource = 'http-login';
  }

  if (config.locationEnabled) {
    startTrip(config.baseUrl, driverToken, config.requestTimeout);
  }

  return {
    baseUrl: config.baseUrl,
    wsUrl: config.wsUrl,
    routeId: config.routeId,
    vehicleId: config.vehicleId,
    driverToken,
    tokenSource,
    wsHoldMs: config.wsHoldMs,
  };
}

export function teardown(data) {
  if (!config.locationEnabled || !data || !data.driverToken) {
    return;
  }

  const response = http.post(
    `${data.baseUrl}/api/driver/stop`,
    '{}',
    {
      headers: buildDriverHeaders(data.driverToken),
      timeout: config.requestTimeout,
      tags: { endpoint: 'driver_stop' },
    }
  );

  if (!isApiSuccess(response)) {
    console.warn(`[k6-load-test] failed to stop trip in teardown: ${response.status} ${response.body}`);
  }
}

export function overviewRead(data) {
  const response = http.get(
    `${data.baseUrl}/api/user/overview?routeId=${encodeURIComponent(data.routeId)}`,
    {
      timeout: config.requestTimeout,
      tags: { endpoint: 'overview' },
    }
  );

  const ok = isApiSuccess(response);
  overviewApiSuccess.add(ok);

  check(response, {
    'overview returns 200': (res) => res.status === 200,
    'overview payload is successful': () => ok,
  });
}

export function locationWrite(data) {
  const iteration = exec.scenario.iterationInTest;
  const latitude = roundCoordinate(config.baseLatitude + (iteration % 500) * 0.00005);
  const longitude = roundCoordinate(config.baseLongitude + (iteration % 500) * 0.00005);
  const speed = 8 + (iteration % 4);

  const response = http.post(
    `${data.baseUrl}/api/driver/location`,
    JSON.stringify({
      latitude,
      longitude,
      speed,
    }),
    {
      headers: buildDriverHeaders(data.driverToken),
      timeout: config.requestTimeout,
      tags: { endpoint: 'driver_location' },
    }
  );

  const body = safeJson(response);
  const ok = isApiSuccess(response)
    && body
    && body.data
    && body.data.vehicleId === data.vehicleId
    && body.data.status === 'RUNNING';

  locationApiSuccess.add(ok);

  check(response, {
    'location returns 200': (res) => res.status === 200,
    'location payload is successful': () => ok,
  });
}

export function wsSubscribers(data) {
  let recordedSession = false;
  const recordSession = (value) => {
    if (!recordedSession) {
      wsSessionSuccess.add(value);
      recordedSession = true;
    }
  };

  const response = ws.connect(
    data.wsUrl,
    {
      tags: { endpoint: 'vehicles_ws' },
    },
    (socket) => {
      socket.on('open', () => {
        wsConnectionsOpened.add(1);
        recordSession(true);
        socket.setInterval(() => socket.ping(), config.wsPingIntervalMs);
        socket.setTimeout(() => socket.close(), data.wsHoldMs);
      });

      socket.on('message', (message) => {
        wsMessagesReceived.add(1);
        const parsed = parseJsonString(message);
        const event = parsed && parsed.type === 'vehicle_update'
          ? parsed
          : (parsed && parsed.success === true && parsed.data && parsed.data.type === 'vehicle_update'
              ? parsed.data
              : null);
        if (event) {
          wsVehicleUpdateMessages.add(1);
        }
      });

      socket.on('error', () => {
        wsErrors.add(1);
        recordSession(false);
      });

      socket.on('close', () => {
        wsConnectionsClosed.add(1);
      });
    }
  );

  const handshakeOk = !!response && response.status === 101;
  if (!handshakeOk) {
    recordSession(false);
  }

  check(response, {
    'ws handshake returns 101': (res) => !!res && res.status === 101,
  });
}

function buildScenarios(currentConfig) {
  const scenarios = {};

  if (currentConfig.overviewEnabled) {
    scenarios.overview_read = {
      executor: 'constant-arrival-rate',
      exec: 'overviewRead',
      rate: currentConfig.overviewRate,
      timeUnit: '1s',
      duration: seconds(currentConfig.overviewDurationSec),
      preAllocatedVUs: currentConfig.overviewPreAllocatedVUs,
      maxVUs: currentConfig.overviewMaxVUs,
      gracefulStop: '5s',
    };
  }

  if (currentConfig.wsEnabled) {
    scenarios.ws_subscribers = {
      executor: 'per-vu-iterations',
      exec: 'wsSubscribers',
      vus: currentConfig.wsSubscribers,
      iterations: 1,
      maxDuration: seconds(currentConfig.totalScenarioWindowSec + 10),
      gracefulStop: '5s',
    };
  }

  if (currentConfig.locationEnabled) {
    scenarios.location_write = {
      executor: 'constant-arrival-rate',
      exec: 'locationWrite',
      startTime: seconds(currentConfig.locationStartSec),
      rate: currentConfig.locationRate,
      timeUnit: '1s',
      duration: seconds(currentConfig.locationDurationSec),
      preAllocatedVUs: currentConfig.locationPreAllocatedVUs,
      maxVUs: currentConfig.locationMaxVUs,
      gracefulStop: '5s',
    };
  }

  return scenarios;
}

function buildThresholds(currentConfig) {
  const thresholds = {
    http_req_failed: ['rate<0.01'],
  };

  if (currentConfig.overviewEnabled) {
    thresholds.overview_api_success = ['rate>0.99'];
    thresholds['http_req_duration{endpoint:overview}'] = [`p(95)<${currentConfig.overviewP95Ms}`];
  }

  if (currentConfig.locationEnabled) {
    thresholds.location_api_success = ['rate>0.99'];
    thresholds['http_req_duration{endpoint:driver_location}'] = [`p(95)<${currentConfig.locationP95Ms}`];
  }

  if (currentConfig.wsEnabled) {
    thresholds.ws_session_success = ['rate>0.99'];
    thresholds.ws_vehicle_update_messages = ['count>0'];
  }

  return thresholds;
}

function buildConfig() {
  const baseUrl = trimTrailingSlash(readString('BASE_URL', 'http://127.0.0.1:18080'));
  const overviewDurationSec = readInt('OVERVIEW_DURATION_SEC', 30, 0);
  const locationDurationSec = readInt('LOCATION_DURATION_SEC', 30, 0);
  const wsSubscribers = readInt('WS_SUBSCRIBERS', 50, 0);
  const wsWarmupSec = readInt('WS_WARMUP_SEC', 3, 0);
  const wsDrainSec = readInt('WS_DRAIN_SEC', 5, 0);

  const overviewEnabled = readInt('OVERVIEW_RATE', 20, 0) > 0 && overviewDurationSec > 0;
  const locationEnabled = readInt('LOCATION_RATE', 10, 0) > 0 && locationDurationSec > 0;
  const wsEnabled = wsSubscribers > 0 && locationEnabled;
  const totalScenarioWindowSec = Math.max(
    overviewEnabled ? overviewDurationSec : 0,
    locationEnabled ? wsWarmupSec + locationDurationSec + wsDrainSec : 0
  );

  if (!overviewEnabled && !locationEnabled && !wsEnabled) {
    throw new Error('At least one scenario must be enabled. Set OVERVIEW_RATE or LOCATION_RATE to a value greater than 0.');
  }

  return {
    baseUrl,
    wsUrl: httpToWs(baseUrl) + '/ws/vehicles',
    routeId: readString('ROUTE_ID', 'R1'),
    vehicleId: readString('VEHICLE_ID', 'BUS-01'),
    driverToken: readOptionalString('DRIVER_TOKEN'),
    requestTimeout: readString('REQUEST_TIMEOUT', '10s'),
    mockLoginCode: readOptionalString('MOCK_LOGIN_CODE'),
    mockPhoneCode: readString('MOCK_PHONE_CODE', 'mock-phone:13800000001'),
    baseLatitude: readFloat('BASE_LATITUDE', 36.28),
    baseLongitude: readFloat('BASE_LONGITUDE', 117.33),
    overviewEnabled,
    overviewRate: readInt('OVERVIEW_RATE', 20, 0),
    overviewDurationSec,
    overviewPreAllocatedVUs: readInt('OVERVIEW_PREALLOCATED_VUS', 20, 1),
    overviewMaxVUs: readInt('OVERVIEW_MAX_VUS', 60, 1),
    overviewP95Ms: readInt('OVERVIEW_P95_MS', 500, 1),
    locationEnabled,
    locationStartSec: wsEnabled ? wsWarmupSec : 0,
    locationRate: readInt('LOCATION_RATE', 10, 0),
    locationDurationSec,
    locationPreAllocatedVUs: readInt('LOCATION_PREALLOCATED_VUS', 20, 1),
    locationMaxVUs: readInt('LOCATION_MAX_VUS', 80, 1),
    locationP95Ms: readInt('LOCATION_P95_MS', 300, 1),
    wsEnabled,
    wsSubscribers,
    wsWarmupSec,
    wsDrainSec,
    wsHoldMs: (totalScenarioWindowSec + 2) * 1000,
    wsPingIntervalMs: readInt('WS_PING_INTERVAL_MS', 15000, 1000),
    totalScenarioWindowSec,
  };
}

function ensureBackendReady(baseUrl, timeout) {
  const response = http.get(`${baseUrl}/api/common/routes`, {
    timeout,
    tags: { endpoint: 'routes_probe' },
  });

  if (!isApiSuccess(response)) {
    throw new Error(`backend is not ready: ${response.status} ${response.body}`);
  }
}

function loginDriver(baseUrl, vehicleId, timeout) {
  const loginCode = config.mockLoginCode || `k6-load-test-${vehicleId}`;
  const response = http.post(
    `${baseUrl}/api/driver/phone-login`,
    JSON.stringify({
      loginCode,
      phoneCode: config.mockPhoneCode,
    }),
    {
      headers: {
        'Content-Type': 'application/json',
      },
      timeout,
      tags: { endpoint: 'driver_login' },
    }
  );

  const body = safeJson(response);
  if (
    !isApiSuccess(response)
    || !body
    || !body.data
    || !body.data.loginToken
  ) {
    throw new Error(
      `driver login failed. status=${response.status} body=${response.body}`
    );
  }

  return body.data.loginToken;
}

function startTrip(baseUrl, driverToken, timeout) {
  const response = http.post(
    `${baseUrl}/api/driver/start`,
    '{}',
    {
      headers: buildDriverHeaders(driverToken),
      timeout,
      tags: { endpoint: 'driver_start' },
    }
  );

  if (!isApiSuccess(response)) {
    throw new Error(`failed to start trip before load test: ${response.status} ${response.body}`);
  }
}

function buildDriverHeaders(driverToken) {
  return {
    'Content-Type': 'application/json',
    'X-Driver-Token': driverToken,
  };
}

function isApiSuccess(response) {
  if (!response || response.status < 200 || response.status >= 300) {
    return false;
  }

  const body = safeJson(response);
  return !!body && body.success === true;
}

function safeJson(response) {
  try {
    return response.json();
  } catch (_) {
    return null;
  }
}

function parseJsonString(value) {
  try {
    return JSON.parse(value);
  } catch (_) {
    return null;
  }
}

function readString(name, fallbackValue) {
  const raw = __ENV[name];
  if (raw === undefined || raw === null || raw === '') {
    return fallbackValue;
  }
  return String(raw);
}

function readOptionalString(name) {
  const raw = __ENV[name];
  if (raw === undefined || raw === null || raw === '') {
    return null;
  }
  return String(raw);
}

function readInt(name, fallbackValue, minValue) {
  const raw = __ENV[name];
  if (raw === undefined || raw === null || raw === '') {
    return fallbackValue;
  }

  const parsed = Number(raw);
  if (!Number.isInteger(parsed) || parsed < minValue) {
    throw new Error(`${name} must be an integer >= ${minValue}`);
  }
  return parsed;
}

function readFloat(name, fallbackValue) {
  const raw = __ENV[name];
  if (raw === undefined || raw === null || raw === '') {
    return fallbackValue;
  }

  const parsed = Number(raw);
  if (!Number.isFinite(parsed)) {
    throw new Error(`${name} must be a finite number`);
  }
  return parsed;
}

function trimTrailingSlash(value) {
  return value.replace(/\/+$/, '');
}

function httpToWs(value) {
  return value.replace(/^http/i, 'ws');
}

function seconds(value) {
  return `${value}s`;
}

function roundCoordinate(value) {
  return Number(value.toFixed(6));
}
