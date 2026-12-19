import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
  vus: 4,
  iterations: 80,
  thresholds: { checks: ['rate==1'], http_req_failed: ['rate==0'], http_req_duration: ['p(95)<1000'] },
};

const base = __ENV.BASE_URL || 'http://localhost:2424';
export function setup() {
  if (!__ENV.CUSTOMER_TOKEN || !__ENV.PRODUCT_ID) throw new Error('Provide a test customer token and seeded product ID');
}

export default function () {
  const key = 'k6-' + __VU + '-' + __ITER + '-' + __ENV.RUN_ID;
  const body = JSON.stringify({ items: [{ productId: Number(__ENV.PRODUCT_ID), quantity: 1 }], totalPrice: 0.01 });
  const params = { headers: { 'Content-Type': 'application/json', Authorization: 'Bearer ' + __ENV.CUSTOMER_TOKEN,
    'Idempotency-Key': key } };
  const first = http.post(base + '/order/create', body, params);
  const replay = http.post(base + '/order/create', body, params);
  check(first, { 'checkout accepted': r => r.status === 200 });
  check(replay, { 'same order on retry': r => r.status === 200 && first.status === 200 &&
    r.json('orderId') === first.json('orderId') && r.json('orderTotal') === first.json('orderTotal') });
  sleep(0.05);
}
