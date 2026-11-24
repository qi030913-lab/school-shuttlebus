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
  requestTimeoutMs: 10000,
  wsDrainWaitMs: 3000,
  mode: 'legacy',
  overviewRequests: 400,
  overviewConcurrency: 40,
  locationRequests: 300,
  locationConcurrency: 20,
  wsSubscribers: 50,
  passengerUsers: 100,
  passengerRefreshSec: 10,
  driverCount: 2,
  driverLocationRate: 1,
  durationSec: 60,
  rampSteps: '50,100,200,400,800',
  capacityP95Ms: 500,
  capacityHttpErrorRate: 0.01,
  capacityWsConnectRate: 0.99,
  capacityWsReceiveRate: 95,
  diagnosticsPath: '/api/diagnostics/websocket',
  routeId: 'R1',
  vehicleId: 'BUS-LOAD-TEST',
  driverName: 'Load Test Driver',
  mockPhoneCode: null,
  mysqlBinary: 'mysql',
  verbose: false,
};

let httpRequestTimeoutMs = DEFAULTS.requestTimeoutMs;

function printHelp() {
  console.log(`Usage: node .\\load-test.js [options]

Options:
  --mode <legacy|capacity>         Run the original benchmarks or mixed capacity test. Default: ${DEFAULTS.mode}
  --base-url <url>                 Target backend base URL. Default: ${DEFAULTS.baseUrl}
  --start-backend                  Start backend-springboot before running tests.
  --backend-port <port>            Port used when starting backend. Default: ${DEFAULTS.backendPort}
  --wait-timeout-sec <sec>         Backend readiness timeout. Default: ${DEFAULTS.waitTimeoutSec}
  --request-timeout-ms <ms>        Per HTTP request timeout. Default: ${DEFAULTS.requestTimeoutMs}
  --ws-drain-wait-ms <ms>          Extra wait after location benchmark for queued WebSocket messages. Default: ${DEFAULTS.wsDrainWaitMs}
  --driver-token <token>           Reuse an existing X-Driver-Token and skip DB session setup.
  --route-id <routeId>             Route used for overview and driver session. Default: ${DEFAULTS.routeId}
  --vehicle-id <vehicleId>         Vehicle ID used for load-test driver. Default: ${DEFAULTS.vehicleId}
  --driver-name <name>             Driver name used for load-test driver. Default: ${DEFAULTS.driverName}
  --mock-phone-code <code>         Use development phone-login with a mock-phone:* code before DB fallback.
  --overview-requests <count>      GET /api/user/overview request count. Default: ${DEFAULTS.overviewRequests}
  --overview-concurrency <count>   GET /api/user/overview concurrency. Default: ${DEFAULTS.overviewConcurrency}
  --location-requests <count>      POST /api/driver/location request count. Default: ${DEFAULTS.locationRequests}
  --location-concurrency <count>   POST /api/driver/location concurrency. Default: ${DEFAULTS.locationConcurrency}
  --ws-subscribers <count>         Number of WebSocket subscribers during location test. Default: ${DEFAULTS.wsSubscribers}
  --passenger-users <count>        Capacity mode fixed passenger concurrency. Implies one capacity round.
  --passenger-refresh-sec <sec>    Capacity mode overview refresh interval per passenger. Default: ${DEFAULTS.passengerRefreshSec}
  --driver-count <count>           Capacity mode simulated driver count. Default: ${DEFAULTS.driverCount}
  --driver-location-rate <rate>    Capacity mode location uploads per second per driver. Default: ${DEFAULTS.driverLocationRate}
  --duration-sec <sec>             Capacity mode round duration. Default: ${DEFAULTS.durationSec}
  --ramp-steps <list>              Capacity mode auto-search steps. Default: ${DEFAULTS.rampSteps}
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
  node .\\load-test.js --mode capacity --passenger-users 50 --duration-sec 30
  node .\\load-test.js --mode capacity --duration-sec 60 --ramp-steps 50,100,200,400,800

Notes:
  The script tries /api/driver/phone-login when --mock-phone-code is provided. Otherwise it falls back to creating a local MySQL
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
    capacityFixedUsers: false,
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
      case '--mode':
        options.mode = next();
        break;
      case '--base-url':
        options.baseUrl = next();
        break;
      case '--mock-phone-code':
        options.mockPhoneCode = next();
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
      case '--request-timeout-ms':
        options.requestTimeoutMs = Number(next());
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
      case '--passenger-users':
        options.passengerUsers = Number(next());
        options.capacityFixedUsers = true;
        break;
      case '--passenger-refresh-sec':
        options.passengerRefreshSec = Number(next());
        break;
      case '--driver-count':
        options.driverCount = Number(next());
        break;
      case '--driver-location-rate':
        options.driverLocationRate = Number(next());
        break;
      case '--duration-sec':
        options.durationSec = Number(next());
        break;
      case '--ramp-steps':
        options.rampSteps = next();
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
  validatePositiveInteger(options.requestTimeoutMs, '--request-timeout-ms');
  validateNonNegativeInteger(options.wsDrainWaitMs, '--ws-drain-wait-ms');
  validateMode(options.mode);
  validateNonNegativeInteger(options.overviewRequests, '--overview-requests');
  validatePositiveInteger(options.overviewConcurrency, '--overview-concurrency');
  validateNonNegativeInteger(options.locationRequests, '--location-requests');
  validatePositiveInteger(options.locationConcurrency, '--location-concurrency');
  validateNonNegativeInteger(options.wsSubscribers, '--ws-subscribers');
  validatePositiveInteger(options.passengerUsers, '--passenger-users');
  validatePositiveInteger(options.passengerRefreshSec, '--passenger-refresh-sec');
  validatePositiveInteger(options.driverCount, '--driver-count');
  validatePositiveNumber(options.driverLocationRate, '--driver-location-rate');
  validatePositiveInteger(options.durationSec, '--duration-sec');
  parseRampSteps(options.rampSteps);

  return options;
}

function validateMode(value) {
  if (!['legacy', 'capacity'].includes(value)) {
    throw new Error('--mode must be either legacy or capacity');
  }
}

function validatePositiveInteger(value, flag) {
  if (!Number.isInteger(value) || value <= 0) {
    throw new Error(`${flag} must be a positive integer`);
  }
}

function validatePositiveNumber(value, flag) {
  if (!Number.isFinite(value) || value <= 0) {
    throw new Error(`${flag} must be a positive number`);
  }
}

function validateNonNegativeInteger(value, flag) {
  if (!Number.isInteger(value) || value < 0) {
    throw new Error(`${flag} must be a non-negative integer`);
  }
}

function parseRampSteps(value) {
  const steps = String(value || '')
    .split(',')
    .map((part) => Number(part.trim()))
    .filter((value) => Number.isFinite(value));

  if (!steps.length || steps.some((value) => !Number.isInteger(value) || value <= 0)) {
    throw new Error('--ramp-steps must be a comma separated list of positive integers');
  }

  return [...new Set(steps)].sort((left, right) => left - right);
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
  const urlMatch = content.match(/url:\s*(.+)/);
  const userMatch = content.match(/username:\s*(.+)/);
  const passwordMatch = content.match(/password:\s*(.*)/);

  if (!urlMatch || !userMatch || !passwordMatch) {
    throw new Error(`Failed to parse datasource config from ${configPath}`);
  }

  const jdbcUrl = resolveSpringPlaceholder(urlMatch[1].trim());
  const jdbcMatch = jdbcUrl.match(/^jdbc:mysql:\/\/([^:/?]+)(?::(\d+))?\/([^?]+)/);
  if (!jdbcMatch) {
    throw new Error(`Unsupported JDBC URL format: ${jdbcUrl}`);
  }

  return {
    host: jdbcMatch[1],
    port: Number(jdbcMatch[2] || '3306'),
    database: jdbcMatch[3],
    user: resolveSpringPlaceholder(userMatch[1].trim()),
    password: resolveSpringPlaceholder(passwordMatch[1].trim()),
  };
}

function resolveSpringPlaceholder(value) {
  const match = String(value || '').match(/^\$\{([^:}]+)(?::([^}]*))?\}$/);
  if (!match) {
    return value;
  }

  const envName = match[1];
  const defaultValue = match[2] || '';
  const envValue = process.env[envName];
  return envValue === undefined || envValue === null || envValue === '' ? defaultValue : envValue;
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
    `INSERT INTO driver_account(open_id, driver_name, phone, vehicle_id, route_id, enabled, pairing_code_hash)`,
    `VALUES ('${escapeSql(openId)}', '${escapeSql(driverName)}', NULL, '${escapeSql(vehicleId)}', '${escapeSql(routeId)}', 1, SHA2('load-test-pairing-code', 256))`,
    `ON DUPLICATE KEY UPDATE open_id = VALUES(open_id), driver_name = VALUES(driver_name), vehicle_id = VALUES(vehicle_id), route_id = VALUES(route_id), enabled = 1, updated_at = NOW();`,
    `INSERT INTO driver_login_session(login_token_hash, open_id, vehicle_id, expire_at)`,
    `VALUES (SHA2('${escapeSql(token)}', 256), '${escapeSql(openId)}', '${escapeSql(vehicleId)}', DATE_ADD(NOW(), INTERVAL 7 DAY))`,
    `ON DUPLICATE KEY UPDATE login_token_hash = VALUES(login_token_hash), vehicle_id = VALUES(vehicle_id), expire_at = VALUES(expire_at), updated_at = NOW();`,
  ].join(' ');

  await runMysqlSql(mysqlConfig, sql);
  return token;
}

async function ensureLoadTestSessionForVehicle(mysqlConfig, options, vehicleId, driverIndex) {
  return ensureLoadTestSession(mysqlConfig, {
    ...options,
    vehicleId,
    driverName: `${options.driverName} ${driverIndex + 1}`,
  });
}

async function ensureCapacitySeedData(mysqlConfig, options, vehicleIds) {
  const routeId = options.routeId.slice(0, 32);
  const values = vehicleIds.map((vehicleId, index) => {
    const driverName = `${options.driverName} ${index + 1}`.slice(0, 64);
    const openId = `loadtest_openid_${vehicleId}`.slice(0, 64);
    return `('${escapeSql(openId)}', '${escapeSql(driverName)}', NULL, '${escapeSql(vehicleId.slice(0, 32))}', '${escapeSql(routeId)}', 1, SHA2('load-test-pairing-code', 256))`;
  }).join(', ');

  const sql = [
    `INSERT INTO route_info(route_id, route_name, service_time)`,
    `VALUES ('${escapeSql(routeId)}', '${escapeSql(routeId)} Load Test Route', '00:00-23:59')`,
    `ON DUPLICATE KEY UPDATE route_name = VALUES(route_name), service_time = VALUES(service_time);`,
    `INSERT INTO driver_account(open_id, driver_name, phone, vehicle_id, route_id, enabled, pairing_code_hash)`,
    `VALUES ${values}`,
    `ON DUPLICATE KEY UPDATE open_id = VALUES(open_id), driver_name = VALUES(driver_name), route_id = VALUES(route_id), enabled = 1, updated_at = NOW();`,
  ].join(' ');

  await runMysqlSql(mysqlConfig, sql);
}

async function tryHttpLogin(baseUrl, options) {
  if (!options.mockPhoneCode) {
    return {
      token: null,
      source: null,
      note: 'mock phone code was not provided',
    };
  }
  try {
    const result = await requestJson(baseUrl, 'POST', '/api/driver/phone-login', {
      loginCode: 'load-test-code-' + Date.now(),
      phoneCode: options.mockPhoneCode,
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
    request.setTimeout(httpRequestTimeoutMs, () => {
      request.destroy(new Error(`request timeout after ${httpRequestTimeoutMs}ms`));
    });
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

function tailFile(filePath, maxChars = 4000) {
  try {
    if (!filePath || !fs.existsSync(filePath)) {
      return '(missing)';
    }
    const content = fs.readFileSync(filePath, 'utf8');
    if (!content) {
      return '(empty)';
    }
    return content.slice(Math.max(0, content.length - maxChars));
  } catch (error) {
    return `(failed to read log: ${error.message})`;
  }
}

function startBackend(options) {
  const logDir = path.join(BACKEND_DIR, '.tmp-loadtest-logs');
  fs.mkdirSync(logDir, { recursive: true });
  const stdoutPath = path.join(logDir, 'backend.stdout.log');
  const stderrPath = path.join(logDir, 'backend.stderr.log');
  const stdout = fs.openSync(stdoutPath, 'w');
  const stderr = fs.openSync(stderrPath, 'w');

  const child = spawn('mvn', ['spring-boot:run'], {
    cwd: BACKEND_DIR,
    stdio: ['ignore', stdout, stderr],
    windowsHide: true,
    shell: process.platform === 'win32',
    env: {
      ...process.env,
      ...buildBackendDatasourceEnv(options),
      SERVER_PORT: String(options.backendPort),
      WECHAT_MINIAPP_MOCK_LOGIN_ENABLED: 'true',
      SPRING_PROFILES_ACTIVE: 'dev',
      SHUTTLE_DEBUG_ENDPOINTS_ENABLED: 'true',
    },
  });

  const backendProcess = {
    pid: child.pid,
    stdoutPath,
    stderrPath,
  };
  Object.defineProperty(backendProcess, 'child', {
    value: child,
    enumerable: false,
  });
  return backendProcess;
}

function buildBackendDatasourceEnv(options) {
  const env = {};
  if (options.mysqlHost || options.mysqlPort || options.mysqlDatabase) {
    const datasourceConfig = parseSpringDatasourceConfig(SPRING_CONFIG_PATH);
    const host = options.mysqlHost || datasourceConfig.host;
    const port = options.mysqlPort || datasourceConfig.port;
    const database = options.mysqlDatabase || datasourceConfig.database;
    env.SPRING_DATASOURCE_URL = `jdbc:mysql://${host}:${port}/${database}?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true`;
  }
  if (options.mysqlUser) {
    env.SPRING_DATASOURCE_USERNAME = options.mysqlUser;
  }
  if (options.mysqlPassword !== undefined) {
    env.SPRING_DATASOURCE_PASSWORD = options.mysqlPassword;
  }
  return env;
}

async function stopStartedBackend(backendProcess) {
  if (!backendProcess || !backendProcess.child || backendProcess.child.exitCode !== null) {
    return;
  }

  if (process.platform === 'win32') {
    await execFileAsync('taskkill', ['/PID', String(backendProcess.pid), '/T', '/F']).catch(() => null);
    return;
  }

  backendProcess.child.kill('SIGTERM');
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

function createMetricCollector(totalRequests = 0, concurrency = 0) {
  const durations = [];
  const failures = [];
  let ok = 0;
  let fail = 0;

  return {
    record(result, durationMs) {
      durations.push(durationMs);
      if (result && result.statusCode >= 200 && result.statusCode < 300 && result.data && result.data.success !== false) {
        ok += 1;
        return;
      }
      fail += 1;
      failures.push(result || { statusCode: 0, error: 'unknown' });
    },
    snapshot(totalMs) {
      durations.sort((left, right) => left - right);
      const durationSum = durations.reduce((sum, value) => sum + value, 0);
      const groupedFailures = {};
      for (const failure of failures) {
        const key = `${failure.statusCode}|${(failure.data && (failure.data.message || failure.data.msg)) || failure.error || 'unknown'}`;
        groupedFailures[key] = (groupedFailures[key] || 0) + 1;
      }
      const completed = ok + fail;
      return {
        totalRequests: totalRequests || completed,
        concurrency,
        ok,
        fail,
        errorRate: completed > 0 ? round(fail / completed) : 0,
        totalMs: round(totalMs),
        rps: totalMs > 0 ? round(completed / (totalMs / 1000)) : 0,
        avgMs: round(durationSum / durations.length),
        p50Ms: round(pickPercentile(durations, 0.5)),
        p95Ms: round(pickPercentile(durations, 0.95)),
        p99Ms: round(pickPercentile(durations, 0.99)),
        groupedFailures,
      };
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

  const diagnosticsAfterDrain = await waitForBroadcastDrain(options, diagnosticsBefore);
  const expectedBroadcastMessages = benchmarkResult.ok * subscribers.getOpenCount();
  if (expectedBroadcastMessages > 0) {
    await waitForSubscriberMessages(subscribers, expectedBroadcastMessages, options);
  }
  const websocketMessagesReceived = subscribers.getMessageCount();
  const websocketCloseEvents = subscribers.getCloseCount();
  const websocketErrorEvents = subscribers.getErrorCount();
  await subscribers.closeAll();
  await stopTrip(options.baseUrl, token).catch(() => null);
  const diagnosticsAfter = diagnosticsAfterDrain
    || await tryFetchDiagnostics(options.baseUrl, options.diagnosticsPath, options);
  const diagnosticsDelta = diagnosticsBefore && diagnosticsAfter
    ? diffNumericObjects(diagnosticsBefore, diagnosticsAfter)
    : null;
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

async function runTimedHttpLoop(durationMs, concurrency, taskFactory) {
  const metrics = createMetricCollector(0, concurrency);
  const deadline = performance.now() + durationMs;
  const startedAt = performance.now();
  let index = 0;

  async function worker() {
    while (performance.now() < deadline) {
      const current = index;
      index += 1;
      const requestStartedAt = performance.now();
      try {
        const result = await taskFactory(current);
        metrics.record(result, performance.now() - requestStartedAt);
      } catch (error) {
        metrics.record({ statusCode: 0, error: error.message }, performance.now() - requestStartedAt);
      }
    }
  }

  await Promise.all(Array.from({ length: concurrency }, () => worker()));
  return metrics.snapshot(performance.now() - startedAt);
}

async function runRateLoop(durationMs, ratePerSec, taskFactory) {
  const metrics = createMetricCollector(0, Math.max(1, Math.ceil(ratePerSec)));
  const intervalMs = 1000 / ratePerSec;
  const startedAt = performance.now();
  const deadline = startedAt + durationMs;
  const pending = new Set();
  let index = 0;
  let nextAt = startedAt;

  while (performance.now() < deadline) {
    const now = performance.now();
    if (now < nextAt) {
      await delay(Math.min(25, nextAt - now));
      continue;
    }

    const current = index;
    index += 1;
    nextAt += intervalMs;
    const requestStartedAt = performance.now();
    const promise = Promise.resolve()
      .then(() => taskFactory(current))
      .then((result) => metrics.record(result, performance.now() - requestStartedAt))
      .catch((error) => metrics.record({ statusCode: 0, error: error.message }, performance.now() - requestStartedAt))
      .finally(() => pending.delete(promise));
    pending.add(promise);
  }

  await Promise.all(pending);
  return metrics.snapshot(performance.now() - startedAt);
}

async function runCapacityRound(options, mysqlConfig, passengerUsers) {
  const durationMs = options.durationSec * 1000;
  const routeId = options.routeId;
  const driverVehicleIds = Array.from({ length: options.driverCount }, (_, index) => index === 0
    ? options.vehicleId
    : `BUS-LOAD-${String(index + 1).padStart(2, '0')}`);

  await ensureCapacitySeedData(mysqlConfig, options, driverVehicleIds);
  const historyCountBefore = await tryQueryCount(mysqlConfig, 'vehicle_location_history', options);
  const diagnosticsBefore = await tryFetchDiagnostics(options.baseUrl, options.diagnosticsPath, options);
  const subscribers = await openSubscribers(options.baseUrl, passengerUsers);
  const driverTokens = [];

  try {
    for (let index = 0; index < driverVehicleIds.length; index += 1) {
      const token = await ensureLoadTestSessionForVehicle(mysqlConfig, options, driverVehicleIds[index], index);
      driverTokens.push(token);
      const startResult = await startTrip(options.baseUrl, token);
      if (!(startResult.statusCode >= 200 && startResult.statusCode < 300 && startResult.data && startResult.data.success !== false)) {
        throw new Error(`Failed to start trip for ${driverVehicleIds[index]}: ${startResult.raw || JSON.stringify(startResult.data)}`);
      }
    }

    await delay(500);

    const overviewTargetRps = passengerUsers / options.passengerRefreshSec;
    const totalLocationRate = options.driverCount * options.driverLocationRate;
    const overviewPromise = runRateLoop(
      durationMs,
      overviewTargetRps,
      () => requestJson(options.baseUrl, 'GET', `/api/user/overview?routeId=${encodeURIComponent(routeId)}`)
    );

    const locationPromise = runRateLoop(durationMs, totalLocationRate, (iteration) => {
      const driverIndex = iteration % driverTokens.length;
      const latitude = Number((36.28 + driverIndex * 0.01 + (iteration % 1000) * 0.00001).toFixed(6));
      const longitude = Number((117.33 + driverIndex * 0.01 + (iteration % 1000) * 0.00001).toFixed(6));
      return requestJson(options.baseUrl, 'POST', '/api/driver/location', {
        latitude,
        longitude,
        speed: 8 + (iteration % 4),
      }, {
        'X-Driver-Token': driverTokens[driverIndex],
      });
    });

    const [overview, location] = await Promise.all([overviewPromise, locationPromise]);

    const diagnosticsAfterDrain = await waitForBroadcastDrain(options, diagnosticsBefore);
    const diagnosticsAfter = diagnosticsAfterDrain
      || await tryFetchDiagnostics(options.baseUrl, options.diagnosticsPath, options);
    const historyCountAfter = await tryQueryCount(mysqlConfig, 'vehicle_location_history', options);
    const diagnosticsDelta = diagnosticsBefore && diagnosticsAfter
      ? diffNumericObjects(diagnosticsBefore, diagnosticsAfter)
      : null;
    const serverBroadcastDelivered = diagnosticsDelta && Number.isFinite(diagnosticsDelta.broadcastDelivered)
      ? diagnosticsDelta.broadcastDelivered
      : null;
    const serverBroadcastAttempts = diagnosticsDelta && Number.isFinite(diagnosticsDelta.broadcastAttempts)
      ? diagnosticsDelta.broadcastAttempts
      : null;
    const expectedBroadcastMessages = (serverBroadcastAttempts || location.ok) * subscribers.getOpenCount();
    if (expectedBroadcastMessages > 0) {
      await waitForSubscriberMessages(subscribers, expectedBroadcastMessages, options);
    }
    const websocketMessagesReceived = subscribers.getMessageCount();
    const websocketCloseEvents = subscribers.getCloseCount();
    const websocketErrorEvents = subscribers.getErrorCount();
    const clientReceiveRate = expectedBroadcastMessages > 0
      ? round((websocketMessagesReceived / expectedBroadcastMessages) * 100)
      : null;
    const serverDeliverRate = expectedBroadcastMessages > 0 && serverBroadcastDelivered !== null
      ? round((serverBroadcastDelivered / expectedBroadcastMessages) * 100)
      : null;
    const httpCompleted = overview.ok + overview.fail + location.ok + location.fail;
    const httpFailures = overview.fail + location.fail;
    const httpErrorRate = httpCompleted > 0 ? round(httpFailures / httpCompleted) : 0;
    const p95Ms = Math.max(overview.p95Ms, location.p95Ms);
    const wsConnectRate = passengerUsers > 0 ? round(subscribers.getOpenCount() / passengerUsers) : 1;
    const receiveRateForPass = clientReceiveRate === null ? 100 : clientReceiveRate;
    const passed = httpErrorRate < options.capacityHttpErrorRate
      && p95Ms < options.capacityP95Ms
      && wsConnectRate > options.capacityWsConnectRate
      && receiveRateForPass >= options.capacityWsReceiveRate
      && websocketErrorEvents === 0;

    return {
      passengerUsers,
      durationSec: options.durationSec,
      passengerRefreshSec: options.passengerRefreshSec,
      driverCount: options.driverCount,
      driverLocationRate: options.driverLocationRate,
      overviewTargetRps: round(overviewTargetRps),
      locationTargetRps: round(totalLocationRate),
      websocketSubscribersRequested: passengerUsers,
      websocketSubscribersOpen: subscribers.getOpenCount(),
      websocketConnectRate: wsConnectRate,
      websocketMessagesReceived,
      websocketCloseEvents,
      websocketErrorEvents,
      expectedBroadcastMessages,
      serverBroadcastDelivered,
      clientReceiveRate,
      serverDeliverRate,
      historyCountBefore,
      historyCountAfter,
      historyCountDelta: historyCountBefore === null || historyCountAfter === null
        ? null
        : historyCountAfter - historyCountBefore,
      diagnosticsBefore,
      diagnosticsAfter,
      diagnosticsDelta,
      overview,
      location,
      combined: {
        httpCompleted,
        httpFailures,
        httpErrorRate,
        p95Ms,
        passed,
        passCriteria: {
          httpErrorRateLt: options.capacityHttpErrorRate,
          p95MsLt: options.capacityP95Ms,
          websocketConnectRateGt: options.capacityWsConnectRate,
          clientReceiveRateGte: options.capacityWsReceiveRate,
        },
      },
    };
  } finally {
    await subscribers.closeAll().catch(() => null);
    await Promise.all(driverTokens.map((token) => stopTrip(options.baseUrl, token).catch(() => null)));
  }
}

async function runCapacitySearch(options, mysqlConfig) {
  if (options.capacityFixedUsers) {
    const roundResult = await runCapacityRound(options, mysqlConfig, options.passengerUsers);
    return {
      mode: 'capacity',
      search: 'fixed',
      maxPassedPassengerUsers: roundResult.combined.passed ? roundResult.passengerUsers : 0,
      firstFailedPassengerUsers: roundResult.combined.passed ? null : roundResult.passengerUsers,
      rounds: [roundResult],
    };
  }

  const steps = parseRampSteps(options.rampSteps);
  const rounds = [];
  let lastPassed = null;
  let firstFailed = null;

  for (const users of steps) {
    logStep(options, `capacity round passengerUsers=${users}`);
    const result = await runCapacityRound(options, mysqlConfig, users);
    rounds.push(result);
    if (result.combined.passed) {
      lastPassed = result;
      continue;
    }
    firstFailed = result;
    break;
  }

  if (lastPassed && firstFailed && firstFailed.passengerUsers - lastPassed.passengerUsers > 1) {
    let low = lastPassed.passengerUsers;
    let high = firstFailed.passengerUsers;
    while (high - low > Math.max(10, Math.floor(low * 0.1))) {
      const mid = Math.floor((low + high) / 2);
      logStep(options, `capacity binary round passengerUsers=${mid}`);
      const result = await runCapacityRound(options, mysqlConfig, mid);
      rounds.push(result);
      if (result.combined.passed) {
        low = mid;
        lastPassed = result;
      } else {
        high = mid;
        firstFailed = result;
      }
    }
  }

  return {
    mode: 'capacity',
    search: 'ramp-binary',
    maxPassedPassengerUsers: lastPassed ? lastPassed.passengerUsers : 0,
    firstFailedPassengerUsers: firstFailed ? firstFailed.passengerUsers : null,
    rounds,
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

async function waitForBroadcastDrain(options, diagnosticsBefore) {
  await delay(options.wsDrainWaitMs);

  if (!diagnosticsBefore) {
    return null;
  }

  const deadline = Date.now() + Math.max(10_000, options.wsDrainWaitMs);
  let latest = null;
  while (Date.now() < deadline) {
    latest = await tryFetchDiagnostics(options.baseUrl, options.diagnosticsPath, options);
    if (!latest) {
      return null;
    }

    const delta = diffNumericObjects(diagnosticsBefore, latest);
    const fanOutDone = !Number.isFinite(delta.broadcastFanOutSubmitted)
      || delta.broadcastFanOutCompleted >= delta.broadcastFanOutSubmitted;
    const executorQueueSize = Number(latest.broadcastExecutorQueueSize || 0);
    const executorActiveCount = Number(latest.broadcastExecutorActiveCount || 0);
    if (fanOutDone && executorQueueSize === 0 && executorActiveCount === 0) {
      return latest;
    }

    await delay(250);
  }

  return latest;
}

async function waitForSubscriberMessages(subscribers, expectedMessages, options) {
  const deadline = Date.now() + Math.max(10_000, options.wsDrainWaitMs);
  while (Date.now() < deadline && subscribers.getMessageCount() < expectedMessages) {
    await delay(100);
  }
}

async function main() {
  const options = parseArgs(process.argv.slice(2));
  httpRequestTimeoutMs = options.requestTimeoutMs;
  if (options.help) {
    printHelp();
    return;
  }

  const shouldRunLocation = options.mode === 'capacity' || (!options.noLocation && options.locationRequests > 0);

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

  let backendProcess = null;
  if (options.startBackend) {
    logStep(options, 'starting backend on port ' + options.backendPort);
    backendProcess = startBackend(options);
  }

  try {
    logStep(options, 'waiting for backend at ' + options.baseUrl);
    try {
      await waitForBackend(options.baseUrl, options.waitTimeoutSec);
    } catch (error) {
      if (backendProcess) {
        error.message += [
          '',
          'Backend failed to become ready.',
          `stdout: ${backendProcess.stdoutPath}`,
          tailFile(backendProcess.stdoutPath),
          `stderr: ${backendProcess.stderrPath}`,
          tailFile(backendProcess.stderrPath),
        ].join('\n');
      }
      throw error;
    }

    if (options.mode === 'capacity') {
      const result = await runCapacitySearch(options, mysqlConfig);
      console.log(JSON.stringify({
        baseUrl: options.baseUrl,
        backendProcess,
        routeId: options.routeId,
        vehicleId: options.vehicleId,
        ...result,
      }, null, 2));
      return;
    }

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
      backendProcess,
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
  } finally {
    await stopStartedBackend(backendProcess);
  }
}

main().catch((error) => {
  console.error('[load-test] ' + error.message);
  process.exitCode = 1;
});
