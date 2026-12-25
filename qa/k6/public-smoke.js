import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
  vus: 2,
  duration: '30s',
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<3000']
  }
};

const baseUrl = __ENV.BASE_URL || 'https://fabritrack-c0kv.onrender.com';

export default function () {
  const home = http.get(baseUrl);
  check(home, {
    'homepage returns 200': (r) => r.status === 200,
    'homepage responds within 3 seconds': (r) => r.timings.duration < 3000
  });

  const login = http.get(`${baseUrl}/login.html`);
  check(login, {
    'login route returns 200': (r) => r.status === 200
  });

  sleep(1);
}
