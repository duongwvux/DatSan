import http from 'k6/http';
import { sleep } from 'k6';
import { Counter, Trend } from 'k6/metrics';

const fixture = JSON.parse(open(__ENV.FIXTURE));
const scenario = __ENV.SCENARIO || 'race';
if (!['race', 'warmup', 'throughput'].includes(scenario)) throw new Error('Unknown SCENARIO');
const iterations = scenario === 'race' ? 1 : scenario === 'warmup' ? 20 : 200;
const expectedCreated = scenario === 'race' ? 1 : 100 * iterations;
const expectedConflicts = scenario === 'race' ? 99 : 0;
const created = new Counter('booking_created');
const conflict = new Counter('slot_conflict');
const unexpected = new Counter('unexpected_response');
const wrongThread = new Counter('wrong_thread_mode');
const started = new Trend('request_started_at');
const ended = new Trend('request_ended_at');
const launchDelay = new Trend('launch_delay_ms');

export const options = {
  scenarios: {
    booking: { executor: 'per-vu-iterations', vus: 100, iterations, maxDuration: '3m' },
  },
  thresholds: {
    booking_created: [`count==${expectedCreated}`],
    slot_conflict: [`count==${expectedConflicts}`],
    unexpected_response: ['count==0'],
    wrong_thread_mode: ['count==0'],
    http_reqs: [`count==${100 * iterations}`],
    http_req_failed: ['rate==0'],
  },
  summaryTrendStats: ['avg', 'min', 'med', 'max', 'p(95)', 'p(99)'],
};

// 409 is expected only for the contention test; its error code is checked below.
http.setResponseCallback(http.expectedStatuses(...(scenario === 'race' ? [201, 409] : [201])));

export function setup() {
  return { releaseAt: Date.now() + 2000 };
}

export default function (data) {
  const member = fixture.members[__VU - 1];
  if (__ITER === 0) sleep(Math.max(0, data.releaseAt - Date.now()) / 1000);
  const courtId = scenario === 'race' ? fixture.raceCourt
    : scenario === 'warmup' ? member.warmupCourt : member.benchmarkCourt;
  // Distinct hour-long slots per member for the throughput test, within the booking window.
  const start = new Date(fixture.startAt).getTime()
    + Math.floor(__ITER / 10) * 86400000 + (__ITER % 10) * 3600000;
  const phase = { race: 'a001', warmup: 'a002', throughput: 'a003' }[scenario];
  const key = `${fixture.keyPrefix}-${__VU.toString(16).padStart(4, '0')}-4000-${phase}-${(__ITER + 1).toString(16).padStart(12, '0')}`;
  const sent = Date.now();
  started.add(sent);
  if (__ITER === 0) launchDelay.add(sent - data.releaseAt);
  const response = http.post(`${__ENV.BASE_URL || 'http://127.0.0.1:18080'}/api/v1/bookings`, JSON.stringify({
    courtId, startAt: new Date(start).toISOString(), endAt: new Date(start + 3600000).toISOString(),
    discountCode: null, note: `k6-${scenario}`,
  }), {
    headers: { Authorization: `Bearer ${member.token}`, 'Content-Type': 'application/json', 'Idempotency-Key': key },
    timeout: '60s', tags: { name: 'POST /api/v1/bookings' },
  });
  ended.add(Date.now());
  let body = {};
  try { body = response.json(); } catch (_) { /* Count invalid responses below. */ }
  const success = response.status === 201 && body.status === 'HOLD' && !!body.id;
  const occupied = scenario === 'race' && response.status === 409 && body.code === 'BOOKING_SLOT_TAKEN';
  created.add(success ? 1 : 0);
  conflict.add(occupied ? 1 : 0);
  unexpected.add(success || occupied ? 0 : 1);
  wrongThread.add(response.headers['X-Load-Thread-Mode'] === (fixture.virtualThreads ? 'virtual' : 'platform') ? 0 : 1);
}

export function handleSummary(data) {
  const seconds = (data.metrics.request_ended_at.values.max - data.metrics.request_started_at.values.min) / 1000;
  const result = {
    scenario, virtualThreads: fixture.virtualThreads, vus: 100, iterationsPerVu: iterations,
    activeSeconds: seconds,
    requestsPerSecond: data.metrics.http_reqs.values.count / seconds,
    metrics: data.metrics,
  };
  return { [__ENV.SUMMARY || 'summary.json']: JSON.stringify(result, null, 2) };
}
