import http from 'k6/http';
import { check, group, sleep } from 'k6';
import { Counter, Rate } from 'k6/metrics';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080/api/v1';
const SCENARIO = __ENV.SCENARIO || 'auth-home';
const STUDENT_PREFIX = __ENV.STUDENT_PREFIX || 'perf_student_';
const STUDENT_PASSWORD = __ENV.STUDENT_PASSWORD || __ENV.SEED_STUDENT_PASSWORD;
const STUDENT_COUNT = Number(__ENV.STUDENT_COUNT || 600);
const TEACHER_USER = __ENV.TEACHER_USER || 'teacher01';
const TEACHER_PASSWORD = __ENV.TEACHER_PASSWORD || __ENV.SEED_TEACHER_PASSWORD;
const ADMIN_USER = __ENV.ADMIN_USER || 'admin';
const ADMIN_PASSWORD = __ENV.ADMIN_PASSWORD || __ENV.SEED_ADMIN_PASSWORD;
const CLASS_ID = Number(__ENV.CLASS_ID || 1);
const CORRECT_RATE = Number(__ENV.CORRECT_RATE || 0.7);
const NETWORK_RETRIES = Number(__ENV.NETWORK_RETRIES || 2);
const FULL_QUIZ_START_JITTER_SECONDS = Number(__ENV.FULL_QUIZ_START_JITTER_SECONDS || 2);
const TARGET_VUS = Number(__ENV.TARGET_VUS || 300);
const WARMUP_VUS = Math.min(100, TARGET_VUS);
const PASSING_COMPLETE_SESSIONS = Math.max(1, Math.floor(TARGET_VUS * 0.99));

export const completeSessions = new Counter('complete_sessions');
export const submitSuccess = new Rate('submit_success');
export const ratingUpdated = new Rate('rating_updated');
export const leaderboardSuccess = new Rate('leaderboard_success');

const commonThresholds = {
  http_req_failed: ['rate<0.01'],
};

const scenarioOptions = {
  smoke: {
    scenarios: {
      smoke_auth_home: {
        executor: 'constant-vus',
        exec: 'authHomeScenario',
        vus: 3,
        duration: '30s',
      },
    },
    thresholds: {
      ...commonThresholds,
      'http_req_duration{api:student_home}': ['p(95)<3000'],
      'http_req_duration{api:leaderboard_global}': ['p(95)<3000'],
    },
  },
  'auth-home': {
    scenarios: {
      ramp_100: {
        executor: 'ramping-vus',
        exec: 'authHomeScenario',
        stages: [
          { duration: '1m', target: 100 },
          { duration: '5m', target: WARMUP_VUS },
          { duration: '1m', target: 0 },
        ],
      },
      steady_target: {
        executor: 'ramping-vus',
        exec: 'authHomeScenario',
        startTime: '7m',
        stages: [
          { duration: '2m', target: TARGET_VUS },
          { duration: '10m', target: TARGET_VUS },
          { duration: '1m', target: 0 },
        ],
      },
    },
    thresholds: {
      ...commonThresholds,
      'http_req_duration{api:student_home}': ['p(95)<1000'],
      'http_req_duration{api:leaderboard_global}': ['p(95)<1000'],
    },
  },
  'full-quiz': {
    scenarios: {
      complete_quiz: {
        executor: 'per-vu-iterations',
        exec: 'fullQuizScenario',
        vus: TARGET_VUS,
        iterations: 1,
        maxDuration: '20m',
      },
    },
    thresholds: {
      ...commonThresholds,
      'http_req_duration{api:submit_answer}': ['p(95)<2000'],
      complete_sessions: [`count>=${PASSING_COMPLETE_SESSIONS}`],
      submit_success: ['rate>=0.99'],
      rating_updated: ['rate>=0.99'],
    },
  },
  'leaderboard-hot': {
    scenarios: {
      leaderboard_hot: {
        executor: 'constant-vus',
        exec: 'leaderboardHotScenario',
        vus: TARGET_VUS,
        duration: '10m',
      },
    },
    thresholds: {
      ...commonThresholds,
      'http_req_duration{api:leaderboard_global}': ['p(95)<1000'],
      'http_req_duration{api:leaderboard_class}': ['p(95)<1000'],
      leaderboard_success: ['rate>=0.99'],
    },
  },
  'teacher-backoffice': {
    scenarios: {
      teacher_reads: {
        executor: 'constant-vus',
        exec: 'teacherBackofficeScenario',
        vus: 10,
        duration: '10m',
      },
    },
    thresholds: {
      ...commonThresholds,
      'http_req_duration{api:teacher_students}': ['p(95)<2000'],
      'http_req_duration{api:teacher_questions}': ['p(95)<2000'],
    },
  },
  'spike-recovery': {
    scenarios: {
      spike: {
        executor: 'ramping-vus',
        exec: 'authHomeScenario',
        stages: [
          { duration: '1m', target: 50 },
          { duration: '30s', target: TARGET_VUS },
          { duration: '3m', target: TARGET_VUS },
          { duration: '30s', target: 50 },
          { duration: '2m', target: 50 },
          { duration: '30s', target: 0 },
        ],
      },
    },
    thresholds: {
      ...commonThresholds,
      'http_req_duration{api:student_home}': ['p(95)<1500'],
      'http_req_duration{api:leaderboard_global}': ['p(95)<1500'],
    },
  },
};

export const options = scenarioOptions[SCENARIO] || scenarioOptions['auth-home'];

const tokenCache = {};

function studentUsername() {
  const id = ((__VU - 1) % STUDENT_COUNT) + 1;
  return `${STUDENT_PREFIX}${String(id).padStart(4, '0')}`;
}

function request(method, path, body, token, tags = {}) {
  const payload = body === null || body === undefined ? null : JSON.stringify(body);
  let response = null;
  for (let attempt = 0; attempt <= NETWORK_RETRIES; attempt += 1) {
    response = rawRequest(method, path, payload, token, tags);
    if (response.status !== 0 || attempt >= NETWORK_RETRIES) {
      break;
    }
    sleep(0.1 + Math.random() * 0.4);
  }
  let json = null;
  try {
    json = response.json();
  } catch (_) {
    json = null;
  }
  check(response, {
    [`${method} ${path} status 2xx`]: (res) => res.status >= 200 && res.status < 300,
    [`${method} ${path} api success`]: () => json && json.code === 0,
  });
  return { response, json, data: json && json.data };
}

function rawRequest(method, path, payload, token, tags = {}) {
  const params = {
    headers: {
      'Content-Type': 'application/json',
    },
    tags,
  };
  if (token) {
    params.headers.Authorization = `Bearer ${token}`;
  }
  return http.request(method, `${BASE_URL}${path}`, payload, params);
}

function login(username, password) {
  const result = request('POST', '/auth/login', { username, password }, null, { api: 'login' });
  return result.data && result.data.accessToken;
}

function studentToken() {
  const username = studentUsername();
  if (!tokenCache[username]) {
    tokenCache[username] = login(username, STUDENT_PASSWORD);
  }
  return tokenCache[username];
}

function answerFor(question) {
  const shouldAnswerCorrect = Math.random() < CORRECT_RATE;
  if (!question || question.questionType === 'CHOICE') {
    return shouldAnswerCorrect ? 'A' : 'D';
  }
  return shouldAnswerCorrect ? '1' : '999';
}

export function authHomeScenario() {
  const token = studentToken();
  const roll = Math.random();
  if (roll < 0.35) {
    request('GET', '/student/home', null, token, { api: 'student_home' });
  } else if (roll < 0.65) {
    request('GET', '/leaderboard/global?pageNo=1&pageSize=20', null, token, { api: 'leaderboard_global' });
  } else if (roll < 0.85) {
    request('GET', `/leaderboard/class/${CLASS_ID}?pageNo=1&pageSize=20`, null, token, { api: 'leaderboard_class' });
  } else {
    request('GET', '/auth/profile', null, token, { api: 'profile' });
  }
  sleep(Math.random() * 2);
}

export function fullQuizScenario() {
  sleep(Math.random() * FULL_QUIZ_START_JITTER_SECONDS);
  const token = studentToken();
  group('complete 20 question quiz', () => {
    const start = request('POST', '/quiz/start', null, token, { api: 'quiz_start' });
    let sessionId = start.data && start.data.sessionId;
    let itemNo = start.data && start.data.itemNo;
    let question = start.data && start.data.question;
    if (!sessionId) {
      submitSuccess.add(false);
      return;
    }
    for (let index = 0; index < 20; index += 1) {
      if (!itemNo || !question) {
        const current = request('GET', `/quiz/sessions/${sessionId}/current`, null, token, { api: 'current_question' });
        itemNo = current.data && current.data.itemNo;
        question = current.data && current.data.question;
      }
      const submit = request(
        'POST',
        `/quiz/sessions/${sessionId}/answers`,
        { itemNo, answer: answerFor(question), clientSubmitAt: new Date().toISOString() },
        token,
        { api: 'submit_answer' },
      );
      const ok = submit.json && submit.json.code === 0;
      submitSuccess.add(ok);
      if (!ok) {
        return;
      }
      if (submit.data && submit.data.result) {
        completeSessions.add(1);
        ratingUpdated.add(Boolean(submit.data.result.summary && submit.data.result.summary.ratingAfter !== null));
        return;
      }
      itemNo = submit.data && submit.data.nextQuestion && submit.data.nextQuestion.itemNo;
      question = submit.data && submit.data.nextQuestion && submit.data.nextQuestion.question;
      sleep(Math.random() * 0.5);
    }
  });
}

export function leaderboardHotScenario() {
  const token = studentToken();
  const result = Math.random() < 0.8
    ? request('GET', '/leaderboard/global?pageNo=1&pageSize=50', null, token, { api: 'leaderboard_global' })
    : request('GET', `/leaderboard/class/${CLASS_ID}?pageNo=1&pageSize=50`, null, token, { api: 'leaderboard_class' });
  leaderboardSuccess.add(Boolean(result.json && result.json.code === 0));
  sleep(Math.random());
}

export function teacherBackofficeScenario() {
  const token = tokenCache.teacher || (tokenCache.teacher = login(TEACHER_USER, TEACHER_PASSWORD));
  const adminToken = tokenCache.admin || (tokenCache.admin = login(ADMIN_USER, ADMIN_PASSWORD));
  const roll = Math.random();
  if (roll < 0.35) {
    request('GET', `/teacher/classes/${CLASS_ID}/students?pageNo=1&pageSize=30`, null, token, { api: 'teacher_students' });
  } else if (roll < 0.7) {
    request('GET', '/teacher/questions?pageNo=1&pageSize=30', null, token, { api: 'teacher_questions' });
  } else if (roll < 0.85) {
    request('GET', '/teacher/classes', null, token, { api: 'teacher_classes' });
  } else {
    request('GET', '/admin/configs', null, adminToken, { api: 'admin_configs' });
  }
  sleep(Math.random() * 2);
}
