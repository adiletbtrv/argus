import assert from 'node:assert/strict';
import { test } from 'node:test';
import { CaneSimulator, formatTelemetryPacket, sonarPauseMs } from './telemetry';

for (const [distance, motor, p1] of [
  [70, false, false], [55, false, true], [45, true, true],
  [49, true, true], [50, true, true], [51, false, true],
  [59, false, true], [60, false, false], [-1, false, false],
] as const) {
  test(`${distance} см: пороги D9 и телефонного P1`, () => {
    const sim = new CaneSimulator();
    sim.updateInputs({ distanceCm: distance }, 0);
    assert.equal(sim.advance(59).distanceCm, -1);
    assert.equal(sim.advance(60).distanceCm, distance);
    assert.equal(sim.advance(179).packet, null);
    assert.equal(sim.advance(180).packet, `DIST:${distance},DIR:CENTER`);
    assert.equal(sim.snapshot().phoneP1, p1);
    // At 45 cm the first 40 ms pulse ends exactly at 400 ms.
    const start = motor ? 40 + (distance - 5) * 8 : 400;
    assert.equal(sim.advance(start).d9, motor);
    assert.equal(sim.advance(start + 40).d9, false);
  });
}

test('целочисленный интервал паузы, 40 мс HIGH и UART без нулевого дополнения', () => {
  const sim = new CaneSimulator();
  sim.updateInputs({ distanceCm: 50 }, 0);
  assert.equal(sonarPauseMs(1), 40);
  assert.equal(sonarPauseMs(49), 392);
  assert.equal(sonarPauseMs(50), 400);
  assert.equal(sonarPauseMs(51), 0);
  assert.equal(sim.advance(399).d9, false);
  assert.equal(sim.advance(400).d9, true);
  assert.equal(sim.advance(439).d9, true);
  assert.equal(sim.advance(440).d9, false);
  assert.equal(sim.advance(839).d9, false);
  assert.equal(sim.advance(840).d9, true);
  assert.equal(formatTelemetryPacket(5, 'left'), 'DIST:5,DIR:LEFT');
  assert.equal(formatTelemetryPacket(-1, 'center'), 'DIST:-1,DIR:CENTER');
});

test('пакет и P1 меняются только с очередной передачей', () => {
  const sim = new CaneSimulator();
  sim.updateInputs({ distanceCm: 51 }, 0);
  assert.equal(sim.advance(180).phoneP1, true);
  sim.updateInputs({ distanceCm: -1 }, 181);
  assert.equal(sim.advance(240).distanceCm, -1);
  assert.equal(sim.advance(359).packet, 'DIST:51,DIR:CENTER');
  assert.equal(sim.advance(360).packet, 'DIST:-1,DIR:CENTER');
  assert.equal(sim.snapshot().phoneP1, false);
});

for (const [sign, side] of [[-1, 'left'], [1, 'right']] as const) {
  test(`порог и гистерезис ${side} на 249/250 мс`, () => {
    const sim = new CaneSimulator();
    sim.updateInputs({ angleDeg: sign * 24 }, 0);
    assert.equal(sim.advance(300).direction, 'center');
    sim.updateInputs({ angleDeg: sign * 25 }, 300);
    assert.equal(sim.advance(549).activeLed, 'center');
    assert.equal(sim.advance(550).activeLed, side);
    sim.updateInputs({ angleDeg: sign * 17 }, 551);
    assert.equal(sim.advance(850).direction, side);
    sim.updateInputs({ angleDeg: sign * 16 }, 851);
    assert.equal(sim.advance(1100).direction, side);
    assert.equal(sim.advance(1101).direction, 'center');
  });
}

test('короткий взмах, удержание и прямой RIGHT → LEFT', () => {
  const sim = new CaneSimulator();
  sim.updateInputs({ angleDeg: 27 }, 0);
  sim.updateInputs({ angleDeg: 0 }, 249);
  assert.equal(sim.advance(400).direction, 'center');
  sim.updateInputs({ angleDeg: 25 }, 400);
  assert.equal(sim.advance(650).direction, 'right');
  sim.updateInputs({ angleDeg: -25 }, 700);
  assert.equal(sim.advance(949).direction, 'right');
  assert.equal(sim.advance(950).direction, 'left');
  assert.equal(sim.advance(1080).packet, 'DIST:105,DIR:LEFT');
});

test('A1: три отсчёта, один двойной импульс, повтор только после подтверждённого спада', () => {
  const sim = new CaneSimulator();
  sim.updateInputs({ chargingAdc: 512 }, 0);
  assert.equal(sim.advance(80).charging, false);
  sim.updateInputs({ chargingAdc: 513 }, 80);
  assert.equal(sim.advance(139).d9, false);
  assert.equal(sim.advance(140).d9, true);
  assert.equal(sim.advance(199).d9, true);
  assert.equal(sim.advance(200).d9, false);
  assert.equal(sim.advance(259).d9, false);
  assert.equal(sim.advance(260).d9, true);
  assert.equal(sim.advance(320).d9, false);
  assert.equal(sim.advance(499).motorPulseAt, 260);
  sim.updateInputs({ chargingAdc: 0 }, 499);
  assert.equal(sim.advance(539).charging, true);
  assert.equal(sim.advance(540).charging, false);
  sim.updateInputs({ chargingAdc: 1023 }, 540);
  assert.equal(sim.advance(600).d9, true);
});

test('пауза зарядки имеет приоритет над работающим сонаром', () => {
  const sim = new CaneSimulator();
  sim.updateInputs({ distanceCm: 5, chargingAdc: 1023 }, 0);
  assert.equal(sim.advance(119).d9, true);
  assert.equal(sim.advance(150).d9, false);
  assert.equal(sim.advance(179).d9, false);
  assert.equal(sim.advance(180).d9, true);
  assert.equal(sim.snapshot().phoneP1, true);
  assert.equal(sim.advance(240).d9, false);
  assert.equal(sim.advance(279).d9, false);
  assert.equal(sim.advance(280).d9, true);
});
