#!/usr/bin/env node

const fs = require('fs');
const http = require('http');
const path = require('path');
const { performance } = require('perf_hooks');
const { execFile, spawn } = require('child_process');

const REPO_ROOT = fs.existsSync(path.join(__dirname, 'backend-springboot'))
  ? __dirname
  : path.resolve(__dirname, '..');
const BACKEND_DIR = path.join(REPO_ROOT, 'backend-springboot');
const SPRING_CONFIG_PATH = path.join(BACKEND_DIR, 'src', 'main', 'resources', 'application.yml');

const DEFAULTS = {
  baseUrl: 'http://127.0.0.1:18080',
  backendPort: 18080,
  waitTimeoutSec: 120,
  wsDrainWaitMs: 3000,
  overviewRequests: 400,
  overviewConcurrency: 40,
  locationRequests: 300,
  locationConcurrency: 20,
  wsSubscribers: 50,
  diagnosticsPath: '/api/diagnostics/websocket',
  routeId: 'R1',
  vehicleId: 'BUS-LOAD-TEST',
  driverName: 'Load Test Driver',
  mysqlBinary: 'mysql',
  verbose: false,
};

function printHelp() {
  console.log(`Usage: node .\\load-test.js [options]

Options:
  --base-url <url>                 Target backend base URL. Default: ${DEFAULTS.baseUrl}
  --start-backend                  Start backend-springboot before running tests.
  --backend-port <port>            Port used when starting backend. Default: ${DEFAULTS.backendPort}
  --wait-timeout-sec <sec>         Backend readiness timeout. Default: ${DEFAULTS.waitTimeoutSec}
  --ws-drain-wait-ms <ms>          Extra wait after location benchmark for queued WebSocket messages. Default: ${DEFAULTS.wsDrainWaitMs}
  --driver-token <token>           Reuse an existing X-Driver-Token and skip DB session setup.
  --route-id <routeId>             Route used for overview and driver session. Default: ${DEFAULTS.routeId}
  --vehicle-id <vehicleId>         Vehicle ID used for load-test driver. Default: ${DEFAULTS.vehicleId}
  --driver-name <name>             Driver name used for load-test driver. Default: ${DEFAULTS.driverName}
  --overview-requests <count>      GET /api/user/overview request count. Default: ${DEFAULTS.overviewRequests}
  --overview-concurrency <count>   GET /api/user/overview concurrency. Default: ${DEFAULTS.overviewConcurrency}
  --location-requests <count>      POST /api/driver/location request count. Default: ${DEFAULTS.locationRequests}
  --location-concurrency <count>   POST /api/driver/location concurrency. Default: ${DEFAULTS.locationConcurrency}
  --ws-subscribers <count>         Number of WebSocket subscribers during location test. Default: ${DEFAULTS.wsSubscribers}
  --diagnostics-path <path>        Server diagnostics endpoint used for reconciliation. Default: ${DEFAULTS.diagnosticsPath}
  --no-overview                    Skip the overview benchmark.
  --no-location                    Skip the location benchmark.
  --mysql-binary <path>            mysql client executable. Default: ${DEFAULTS.mysqlBinary}
  --mysql-host <host>              Override MySQL host from application.yml.
  --mysql-port <port>              Override MySQL port from application.yml.
  --mysql-user <user>              Override MySQL user from application.yml.
  --mysql-password <password>      Override MySQL password from application.yml.
  --mysql-database <database>      Override MySQL database from application.yml.
  --verbose                        Print stage logs while running.
  --help                           Show this help.

Examples:
  node .\\load-test.js --base-url http://127.0.0.1:18080
  node .\\load-test.js --start-backend --backend-port 18080
  node .\\load-test.js --base-url http://127.0.0.1:18080 --no-overview --location-requests 500 --ws-subscribers 100

Notes:
  The script tries /api/driver/wx-login first. If login is unavailable, it falls back to creating a local MySQL
  session using backend-springboot/src/main/resources/application.yml.
`);
}

function parseArgs(argv) {
  const options = {
    ...DEFAULTS,
    startBackend: false,
    noOverview: false,
    noLocation: false,
    driverToken: null,
  };

  for (let index = 0; index < argv.length; index += 1) {
    const arg = argv[index];
    const next = () => {
      index += 1;
      if (index >= argv.length) {
        throw new Error(`Missing value for ${arg}`);
      }
      return argv[index];
    };

    switch (arg) {
      case '--help':
        options.help = true;
        break;
      case '--verbose':
        options.verbose = true;
        break;
      case '--base-url':
        options.baseUrl = next();
        break;
      case '--start-backend':
        options.startBackend = true;
        break;
      case '--backend-port':
        options.backendPort = Number(next());
        break;
      case '--wait-timeout-sec':
        options.waitTimeoutSec = Number(next());
        break;
      case '--ws-drain-wait-ms':
        options.wsDrainWaitMs = Number(next());
        break;
      case '--driver-token':
        options.driverToken = next();
        break;
      case '--route-id':
        options.routeId = next();
        break;
      case '--vehicle-id':
        options.vehicleId = next();
        break;
      case '--driver-name':
        options.driverName = next();
        break;
      case '--overview-requests':
        options.overviewRequests = Number(next());
        break;
      case '--overview-concurrency':
        options.overviewConcurrency = Number(next());
        break;
      case '--location-requests':
        options.locationRequests = Number(next());
        break;
      case '--location-concurrency':
        options.locationConcurrency = Number(next());
        break;
      case '--ws-subscribers':
        options.wsSubscribers = Number(next());
        break;
      case '--diagnostics-path':
        options.diagnosticsPath = next();
        break;
      case '--no-overview':
        options.noOverview = true;
        break;
      case '--no-location':
        options.noLocation = true;
        break;
      case '--mysql-binary':
        options.mysqlBinary = next();
        break;
      case '--mysql-host':
        options.mysqlHost = next();
        break;
      case '--mysql-port':
        options.mysqlPort = Number(next());
        break;
      case '--mysql-user':
        options.mysqlUser = next();
        break;
      case '--mysql-password':
        options.mysqlPassword = next();
        break;
      case '--mysql-database':
        options.mysqlDatabase = next();
        break;
      default:
        throw new Error(`Unknown argument: ${arg}`);
    }
  }

  if (options.startBackend && !argv.includes('--base-url')) {
    options.baseUrl = `http://127.0.0.1:${options.backendPort}`;
  }

  validatePositiveInteger(options.backendPort, '--backend-port');
  validatePositiveInteger(options.waitTimeoutSec, '--wait-timeout-sec');
  validateNonNegativeInteger(options.wsDrainWaitMs, '--ws-drain-wait-ms');
  validateNonNegativeInteger(options.overviewRequests, '--overview-requests');
  validatePositiveInteger(options.overviewConcurrency, '--overview-concurrency');
  validateNonNegativeInteger(options.locationRequests, '--location-requests');
  validatePositiveInteger(options.locationConcurrency, '--location-concurrency');
  validateNonNegativeInteger(options.wsSubscribers, '--ws-subscribers');

  return options;
}

function validatePositiveInteger(value, flag) {
  if (!Number.isInteger(value) || value <= 0) {
    throw new Error(`${flag} must be a positive integer`);
  }
}

function validateNonNegativeInteger(value, flag) {
  if (!Number.isInteger(value) || value < 0) {
    throw new Error(`${flag} must be a non-negative integer`);
  }
}

function execFileAsync(command, args, options = {}) {
  return new Promise((resolve, reject) => {
    execFile(command, args, options, (error, stdout, stderr) => {
      if (error) {
        const wrapped = new Error(stderr || error.message);
        wrapped.cause = error;
        reject(wrapped);
        return;
      }
      resolve({ stdout, stderr });
    });
  });
}

function parseSpringDatasourceConfig(configPath) {
  const content = fs.readFileSync(configPath, 'utf8');
  const urlMatch = content.match(/url:\s*(jdbc:mysql:\/\/[^\s]+)/);
  const userMatch = content.match(/username:\s*([^\s]+)/);
  const passwordMatch = content.match(/password:\s*([^\s]+)/);

  if (!urlMatch || !userMatch || !passwordMatch) {
    throw new Error(`Failed to parse datasource config from ${configPath}`);
  }

  const jdbcUrl = urlMatch[1];
  const jdbcMatch = jdbcUrl.match(/^jdbc:mysql:\/\/([^:/?]+)(?::(\d+))?\/([^?]+)/);
  if (!jdbcMatch) {
    throw new Error(`Unsupported JDBC URL format: ${jdbcUrl}`);
  }

  return {
    host: jdbcMatch[1],
    port: Number(jdbcMatch[2] || '3306'),
    database: jdbcMatch[3],
    user: userMatch[1],
    password: passwordMatch[1],
  };
}

function escapeSql(value) {
  return String(value).split(`'`).join(`''`);
}

function formatFailure(result) {
  if (!result) {
    return 'unknown';
  }
  if (result.error) {
    return result.error;
  }
  if (result.data && (result.data.message || result.data.msg)) {
    return String(result.statusCode) + '|' + String(result.data.message || result.data.msg);
  }
  return String(result.statusCode) + '|' + String(result.raw || 'unknown');
}

async function runMysqlSql(mysqlConfig, sql) {
  const args = [
    `--host=${mysqlConfig.host}`,
    `--port=${mysqlConfig.port}`,
    `--user=${mysqlConfig.user}`,
    `--password=${mysqlConfig.password}`,
    `--database=${mysqlConfig.database}`,
    '-N',
    '-e',
    sql,
  ];
  return execFileAsync(mysqlConfig.binary, args, { cwd: REPO_ROOT, windowsHide: true, maxBuffer: 1024 * 1024 * 16 });
}

async function queryCount(mysqlConfig, tableName) {
  const sql = `SELECT COUNT(*) FROM ${tableName};`;
  const { stdout } = await runMysqlSql(mysqlConfig, sql);
  return Number(String(stdout).trim().split(/\s+/).pop() || '0');
}

async function tryQueryCount(mysqlConfig, tableName, options) {
  try {
    return await queryCount(mysqlConfig, tableName);
  } catch (error) {
    logStep(options, 'skipping ' + tableName + ' count: ' + error.message);
    return null;
  }
}

async function ensureLoadTestSession(mysqlConfig, options) {
  if (options.driverToken) {
    return options.driverToken;
  }

  const openId = `loadtest_openid_${options.vehicleId}`.slice(0, 64);
  const driverName = options.driverName.slice(0, 64);
  const vehicleId = options.vehicleId.slice(0, 32);
  const routeId = options.routeId.slice(0, 32);
  const token = `lt_${Date.now()}_${Math.random().toString(16).slice(2, 14)}`.slice(0, 64);

  const sql = [
    `INSERT INTO driver_account(open_id, driver_name, phone, vehicle_id, route_id, enabled)`,
    `VALUES ('${escapeSql(openId)}', '${escapeSql(driverName)}', NULL, '${escapeSql(vehicleId)}', '${escapeSql(routeId)}', 1)`,
    `ON DUPLICATE KEY UPDATE driver_name = VALUES(driver_name), vehicle_id = VALUES(vehicle_id), route_id = VALUES(route_id), enabled = 1, updated_at = NOW();`,
    `INSERT INTO driver_login_session(login_token, open_id, vehicle_id, expire_at)`,
    `VALUES ('${escapeSql(token)}', '${escapeSql(openId)}', '${escapeSql(vehicleId)}', DATE_ADD(NOW(), INTERVAL 7 DAY))`,
    `ON DUPLICATE KEY UPDATE login_token = VALUES(login_token), vehicle_id = VALUES(vehicle_id), expire_at = VALUES(expire_at), updated_at = NOW();`,
  ].join(' ');

  await runMysqlSql(mysqlConfig, sql);
  return token;
}

async function tryHttpLogin(baseUrl, options) {
  try {
    const result = await requestJson(baseUrl, 'POST', '/api/driver/wx-login', {
      code: 'load-test-code-' + Date.now(),
      driverName: options.driverName,
      vehicleId: options.vehicleId,
      routeId: options.routeId,
    });

    if (
      result.statusCode >= 200
      && result.statusCode < 300
      && result.data
      && result.data.success !== false
      && result.data.data
      && result.data.data.loginToken
    ) {
      return {
        token: result.data.data.loginToken,
        source: 'http-login',
        note: null,
      };
    }

    return {
      token: null,
      source: null,
      note: formatFailure(result),
    };
  } catch (error) {
    return {
      token: null,
      source: null,
      note: error.message,
    };
  }
}

async function ensureDriverToken(baseUrl, mysqlConfig, options) {
  if (options.driverToken) {
    return {
      token: options.driverToken,
      source: 'provided-token',
      note: null,
    };
  }

  const httpLoginResult = await tryHttpLogin(baseUrl, options);
  if (httpLoginResult.token) {
    return httpLoginResult;
  }

  logStep(options, 'HTTP login unavailable, falling back to MySQL session setup: ' + httpLoginResult.note);
  const token = await ensureLoadTestSession(mysqlConfig, options);
  return {
    token,
    source: 'mysql-session',
    note: httpLoginResult.note,
  };
}

async function requestJson(baseUrl, method, requestPath, body = null, headers = {}) {
  const target = new URL(requestPath, baseUrl);
  return new Promise((resolve, reject) => {
    const payload = body ? JSON.stringify(body) : null;
    const request = http.request(target, {
      method,
      headers: {
        'Content-Type': 'application/json',
        ...(payload ? { 'Content-Length': Buffer.byteLength(payload) } : {}),
        ...headers,
      },
    }, (response) => {
      let raw = '';
      response.setEncoding('utf8');
      response.on('data', (chunk) => {
        raw += chunk;
      });
      response.on('end', () => {
        let data = null;
        try {
          data = raw ? JSON.parse(raw) : null;
        } catch (error) {
          reject(error);
          return;
        }
        resolve({ statusCode: response.statusCode, data, raw });
      });
    });
    request.on('error', reject);
    if (payload) {
      request.write(payload);
    }
    request.end();
  });
}

async function tryFetchDiagnostics(baseUrl, diagnosticsPath, options) {
  if (!diagnosticsPath) {
    return null;
  }

  try {
    const result = await requestJson(baseUrl, 'GET', diagnosticsPath);
    if (
      result.statusCode >= 200
      && result.statusCode < 300
      && result.data
      && result.data.success !== false
      && result.data.data
      && typeof result.data.data === 'object'
    ) {
      return result.data.data;
    }
    logStep(options, 'diagnostics endpoint returned non-success payload: ' + formatFailure(result));
    return null;
  } catch (error) {
    logStep(options, 'diagnostics endpoint unavailable: ' + error.message);
    return null;
  }
}

function isShuttleRoutesResponse(result) {
  return !!(
    result
    && result.statusCode === 200
    && result.data
    && result.data.success === true
    && Array.isArray(result.data.data)
  );
}

async function waitForBackend(baseUrl, timeoutSec) {
  const deadline = Date.now() + timeoutSec * 1000;
  let lastError = null;

  while (Date.now() < deadline) {
    try {
      const result = await requestJson(baseUrl, 'GET', '/api/common/routes');
      if (isShuttleRoutesResponse(result)) {
        return result;
      }
      lastError = new Error(`Unexpected /api/common/routes response: ${result.raw}`);
    } catch (error) {
      lastError = error;
    }
    await delay(2000);
  }

  throw lastError || new Error(`Timed out waiting for backend at ${baseUrl}`);
}

function delay(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

function logStep(options, message) {
  if (options.verbose) {
    console.log('[load-test] ' + message);
  }
}

function startBackend(options) {
  const jvmArguments = `-Dserver.port=${options.backendPort} -Dwechat.miniapp.mock-login-enabled=true`;

  let command;
  let args;

  if (process.platform === 'win32') {
    command = process.env.ComSpec || 'cmd.exe';
    args = [
      '/d',
      '/s',
      '/c',
      `mvn.cmd spring-boot:run -Dspring-boot.run.jvmArguments=${jvmArguments}`,
    ];
  } else {
    command = 'mvn';
    args = [
      'spring-boot:run',
      `-Dspring-boot.run.jvmArguments=${jvmArguments}`,
    ];
  }

  const child = spawn(command, args, {
    cwd: BACKEND_DIR,
    detached: true,
    stdio: 'ignore',
    windowsHide: true,
  });

  child.unref();
  return child.pid;
}

async function startTrip(baseUrl, token) {
  return requestJson(baseUrl, 'POST', '/api/driver/start', {}, { 'X-Driver-Token': token });
}

async function stopTrip(baseUrl, token) {
  return requestJson(baseUrl, 'POST', '/api/driver/stop', {}, { 'X-Driver-Token': token });
}

async function benchmark(totalRequests, concurrency, taskFactory) {
  const durations = [];
  const failures = [];
  let ok = 0;
  let fail = 0;
  let index = 0;
  const startedAt = performance.now();

  async function worker() {
    while (true) {
      const current = index;
      index += 1;
      if (current >= totalRequests) {
        break;
      }

      const requestStartedAt = performance.now();
      try {
        const result = await taskFactory(current);
        const requestEndedAt = performance.now();
        durations.push(requestEndedAt - requestStartedAt);
        if (result.statusCode >= 200 && result.statusCode < 300 && result.data && result.data.success !== false) {
          ok += 1;
        } else {
          fail += 1;
          failures.push(result);
        }
      } catch (error) {
        const requestEndedAt = performance.now();
        durations.push(requestEndedAt - requestStartedAt);
        fail += 1;
        failures.push({ statusCode: 0, error: error.message });
      }
    }
  }

  await Promise.all(Array.from({ length: concurrency }, () => worker()));
  const endedAt = performance.now();
  durations.sort((left, right) => left - right);
  const durationSum = durations.reduce((sum, value) => sum + value, 0);
  const groupedFailures = {};

  for (const failure of failures) {
    const key = `${failure.statusCode}|${(failure.data && (failure.data.message || failure.data.msg)) || failure.error || 'unknown'}`;
    groupedFailures[key] = (groupedFailures[key] || 0) + 1;
  }

  return {
    totalRequests,
    concurrency,
    ok,
    fail,
    totalMs: round(endedAt - startedAt),
    rps: round(totalRequests / ((endedAt - startedAt) / 1000)),
    avgMs: round(durationSum / durations.length),
    p50Ms: round(pickPercentile(durations, 0.5)),
    p95Ms: round(pickPercentile(durations, 0.95)),
    p99Ms: round(pickPercentile(durations, 0.99)),
    groupedFailures,
  };
}

function pickPercentile(values, percentile) {
  if (!values.length) {
    return 0;
  }
  const index = Math.min(values.length - 1, Math.floor(values.length * percentile));
  return values[index];
}

function round(value) {
  return Number((value || 0).toFixed(2));
}

async function openSubscribers(baseUrl, count) {
  if (!count) {
    return {
      sockets: [],
      getOpenCount: () => 0,
      getMessageCount: () => 0,
      getCloseCount: () => 0,
      getErrorCount: () => 0,
      closeAll: async () => {},
    };
  }

  if (typeof WebSocket !== 'function') {
    throw new Error('Global WebSocket is not available in this Node runtime');
  }

  const wsUrl = baseUrl.replace(/^http/i, 'ws') + '/ws/vehicles';
  const sockets = [];
  let openCount = 0;
  let messageCount = 0;
  let closeCount = 0;
  let errorCount = 0;

  await Promise.all(Array.from({ length: count }, () => new Promise((resolve, reject) => {
    const socket = new WebSocket(wsUrl);
    socket.addEventListener('open', () => {
      openCount += 1;
      sockets.push(socket);
      resolve();
    }, { once: true });
    socket.addEventListener('message', () => {
      messageCount += 1;
    });
    socket.addEventListener('close', () => {
      closeCount += 1;
    });
    socket.addEventListener('error', () => {
      errorCount += 1;
    });
    socket.addEventListener('error', reject, { once: true });
  })));

  return {
    sockets,
    getOpenCount: () => openCount,
    getMessageCount: () => messageCount,
    getCloseCount: () => closeCount,
    getErrorCount: () => errorCount,
    closeAll: async () => {
      await Promise.all(sockets.map((socket) => new Promise((resolve) => {
        let settled = false;
        const finish = () => {
          if (!settled) {
            settled = true;
            resolve();
          }
        };
        socket.addEventListener('close', finish, { once: true });
        try {
          socket.close();
        } catch (_) {
          finish();
          return;
        }
        setTimeout(finish, 1500);
      })));
    },
  };
}

async function runOverviewScenario(options) {
  return {
    name: 'GET /api/user/overview',
    ...await benchmark(options.overviewRequests, options.overviewConcurrency, () => requestJson(options.baseUrl, 'GET', `/api/user/overview?routeId=${encodeURIComponent(options.routeId)}`)),
  };
}

async function runLocationScenario(options, token) {
  const startResult = await startTrip(options.baseUrl, token);
  if (!(startResult.statusCode >= 200 && startResult.statusCode < 300 && startResult.data && startResult.data.success !== false)) {
    throw new Error(`Failed to start trip before location benchmark: ${startResult.raw || JSON.stringify(startResult.data)}`);
  }

  const diagnosticsBefore = await tryFetchDiagnostics(options.baseUrl, options.diagnosticsPath, options);
  const subscribers = await openSubscribers(options.baseUrl, options.wsSubscribers);
  await delay(500);

  let latitude = 36.28;
  let longitude = 117.33;

  const benchmarkResult = await benchmark(options.locationRequests, options.locationConcurrency, (index) => {
    latitude += 0.00001;
    longitude += 0.00001;
    return requestJson(options.baseUrl, 'POST', '/api/driver/location', {
      latitude: Number(latitude.toFixed(6)),
      longitude: Number(longitude.toFixed(6)),
      speed: 8 + (index % 3),
    }, {
      'X-Driver-Token': token,
    });
  });

  await delay(options.wsDrainWaitMs);
  const websocketMessagesReceived = subscribers.getMessageCount();
  const websocketCloseEvents = subscribers.getCloseCount();
  const websocketErrorEvents = subscribers.getErrorCount();
  await subscribers.closeAll();
  await stopTrip(options.baseUrl, token).catch(() => null);
  const diagnosticsAfter = await tryFetchDiagnostics(options.baseUrl, options.diagnosticsPath, options);

  const diagnosticsDelta = diagnosticsBefore && diagnosticsAfter
    ? diffNumericObjects(diagnosticsBefore, diagnosticsAfter)
    : null;
  const expectedBroadcastMessages = benchmarkResult.ok * subscribers.getOpenCount();
  const serverBroadcastDelivered = diagnosticsDelta && Number.isFinite(diagnosticsDelta.broadcastDelivered)
    ? diagnosticsDelta.broadcastDelivered
    : null;
  const serverBroadcastAttempts = diagnosticsDelta && Number.isFinite(diagnosticsDelta.broadcastAttempts)
    ? diagnosticsDelta.broadcastAttempts
    : null;

  return {
    name: 'POST /api/driver/location',
    websocketSubscribers: subscribers.getOpenCount(),
    websocketMessagesReceived,
    websocketCloseEvents,
    websocketErrorEvents,
    websocketDrainWaitMs: options.wsDrainWaitMs,
    expectedBroadcastMessages,
    serverBroadcastAttempts,
    serverBroadcastDelivered,
    clientReceiveRate: expectedBroadcastMessages > 0
      ? round((websocketMessagesReceived / expectedBroadcastMessages) * 100)
      : null,
    serverDeliverRate: expectedBroadcastMessages > 0 && serverBroadcastDelivered !== null
      ? round((serverBroadcastDelivered / expectedBroadcastMessages) * 100)
      : null,
    diagnosticsBefore,
    diagnosticsAfter,
    diagnosticsDelta,
    ...benchmarkResult,
  };
}

function diffNumericObjects(before, after) {
  const diff = {};
  const keys = new Set([...Object.keys(before || {}), ...Object.keys(after || {})]);
  for (const key of keys) {
    const beforeValue = before ? before[key] : undefined;
    const afterValue = after ? after[key] : undefined;
    if (typeof beforeValue === 'number' && typeof afterValue === 'number') {
      diff[key] = afterValue - beforeValue;
      continue;
    }
    if (beforeValue === undefined && typeof afterValue === 'number') {
      diff[key] = afterValue;
      continue;
    }
    if (typeof afterValue === 'number') {
      diff[key] = afterValue;
    }
  }
  return diff;
}

async function main() {
  const options = parseArgs(process.argv.slice(2));
  if (options.help) {
    printHelp();
    return;
  }

  const shouldRunLocation = !options.noLocation && options.locationRequests > 0;

  let mysqlConfig = null;
  if (shouldRunLocation) {
    const datasourceConfig = parseSpringDatasourceConfig(SPRING_CONFIG_PATH);
    mysqlConfig = {
      binary: options.mysqlBinary,
      host: options.mysqlHost || datasourceConfig.host,
      port: options.mysqlPort || datasourceConfig.port,
      user: options.mysqlUser || datasourceConfig.user,
      password: options.mysqlPassword || datasourceConfig.password,
      database: options.mysqlDatabase || datasourceConfig.database,
    };
  }

  let backendPid = null;
  if (options.startBackend) {
    logStep(options, 'starting backend on port ' + options.backendPort);
    backendPid = startBackend(options);
  }

  logStep(options, 'waiting for backend at ' + options.baseUrl);
  await waitForBackend(options.baseUrl, options.waitTimeoutSec);

  let historyCountBefore = null;
  let historyCountAfter = null;
  let tokenInfo = {
    token: null,
    source: null,
    note: null,
  };

  if (shouldRunLocation) {
    logStep(options, 'reading baseline history count');
    historyCountBefore = await tryQueryCount(mysqlConfig, 'vehicle_location_history', options);
    logStep(options, 'ensuring driver token');
    tokenInfo = await ensureDriverToken(options.baseUrl, mysqlConfig, options);
  }

  const results = [];
  if (!options.noOverview && options.overviewRequests > 0) {
    logStep(options, 'running overview benchmark');
    results.push(await runOverviewScenario(options));
  }
  if (shouldRunLocation) {
    logStep(options, 'running location benchmark');
    results.push(await runLocationScenario(options, tokenInfo.token));
  }

  if (shouldRunLocation) {
    logStep(options, 'reading final history count');
    historyCountAfter = await tryQueryCount(mysqlConfig, 'vehicle_location_history', options);
  }

  const output = {
    baseUrl: options.baseUrl,
    backendPid,
    routeId: options.routeId,
    vehicleId: options.vehicleId,
    tokenSource: tokenInfo.source,
    tokenFallbackNote: tokenInfo.note,
    historyCountBefore,
    historyCountAfter,
    historyCountDelta: historyCountBefore === null || historyCountAfter === null
      ? null
      : historyCountAfter - historyCountBefore,
    results,
  };

  console.log(JSON.stringify(output, null, 2));
}

main().catch((error) => {
  console.error('[load-test] ' + error.message);
  process.exitCode = 1;
});
