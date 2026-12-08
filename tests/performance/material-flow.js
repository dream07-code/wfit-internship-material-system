import http from 'k6/http';
import { check, sleep } from 'k6';

const BASE_URL = __ENV.BASE_URL || 'http://127.0.0.1:8080';
const DEMO_PASSWORD = __ENV.DEMO_PASSWORD || 'Demo@123456';

export const options = {
  scenarios: {
    material_flow: {
      executor: 'constant-vus',
      vus: 500,
      duration: __ENV.DURATION || '30s',
    },
  },
  thresholds: {
    http_req_duration: ['p(95)<1500'],
    http_req_failed: ['rate<0.01'],
  },
};

export function setup() {
  const login = http.post(
    `${BASE_URL}/api/v1/auth/login`,
    JSON.stringify({ username: 'student01', password: DEMO_PASSWORD }),
    { headers: { 'Content-Type': 'application/json' } },
  );
  check(login, { 'demo login succeeded': r => r.status === 200 });

  const teacherLogin = http.post(
    `${BASE_URL}/api/v1/auth/login`,
    JSON.stringify({ username: 'teacher01', password: DEMO_PASSWORD }),
    { headers: { 'Content-Type': 'application/json' } },
  );
  check(teacherLogin, { 'teacher login succeeded': r => r.status === 200 });

  return {
    studentToken: login.json('data.accessToken'),
    teacherToken: teacherLogin.json('data.accessToken'),
  };
}

let loggedFailures = 0;

function checkStatus(response, name) {
  const ok = check(response, { [name]: r => r.status === 200 });
  if (!ok && loggedFailures < 20) {
    loggedFailures += 1;
    console.log(`FAIL ${name} status=${response.status} url=${response.url}`);
  }
  return ok;
}

export default function (data) {
  const studentHeaders = {
    Authorization: `Bearer ${data.studentToken}`,
    'Content-Type': 'application/json',
  };
  const teacherHeaders = {
    Authorization: `Bearer ${data.teacherToken}`,
    'Content-Type': 'application/json',
  };

  const submissions = http.get(
    `${BASE_URL}/api/v1/submissions?page=1&pageSize=20`,
    { headers: studentHeaders },
  );
  checkStatus(submissions, 'submission list is successful');

  const materialTypes = http.get(
    `${BASE_URL}/api/v1/material-types?page=1&pageSize=20`,
    { headers: studentHeaders },
  );
  checkStatus(materialTypes, 'material config list is successful');

  const auditQueue = http.get(
    `${BASE_URL}/api/v1/audits?page=1&pageSize=20`,
    { headers: teacherHeaders },
  );
  checkStatus(auditQueue, 'audit queue is successful');

  const notices = http.get(
    `${BASE_URL}/api/v1/notices?page=1&pageSize=20`,
    { headers: studentHeaders },
  );
  checkStatus(notices, 'notice list is successful');

  sleep(1);
}
