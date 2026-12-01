import test from 'node:test';
import assert from 'node:assert/strict';
import {
  clampDistanceCm,
  computeSonarState,
  computeTiltState,
  formatTelemetryPacket,
  getViewModeTargets,
} from './telemetry';
import { CANE_COMPONENTS } from '../data/components';

test('sonar state activates P1 alert below 60 cm and vibration below 50 cm', () => {
  const clear = computeSonarState(110);
  assert.equal(clear.isObstacleAlert, false);
  assert.equal(clear.isVibrationActive, false);
  assert.equal(clear.vibrationPulseHz, 0);
  assert.equal(clear.priorityLabel, 'Путь свободен');

  const waveOnly = computeSonarState(55);
  assert.equal(waveOnly.isObstacleAlert, true);
  assert.equal(waveOnly.isVibrationActive, false);
  assert.equal(waveOnly.priorityLabel, 'P1: Стоп, препятствие');

  const close = computeSonarState(40);
  const veryClose = computeSonarState(12);
  assert.equal(close.isVibrationActive, true);
  assert.equal(veryClose.isVibrationActive, true);
  assert.ok(veryClose.vibrationPulseHz > close.vibrationPulseHz);
  assert.ok(veryClose.vibrationIntensity > close.vibrationIntensity);
});

test('distance clamping handles boundaries and NaN safely', () => {
  assert.equal(clampDistanceCm(3), 10);
  assert.equal(clampDistanceCm(220), 150);
  assert.equal(clampDistanceCm(Number.NaN), 100);
});

test('tilt state computes 25 deg angle and maps D2/D3 turn LEDs', () => {
  const left = computeTiltState('left');
  assert.equal(left.targetAngleDeg, -25);
  assert.equal(left.activeLed, 'left');
  assert.equal(left.activePin, 'D2');
  assert.equal(left.telemetryDir, 'LEFT');

  const center = computeTiltState('center');
  assert.equal(center.targetAngleDeg, 0);
  assert.equal(center.activeLed, 'none');
  assert.equal(center.telemetryDir, 'STRAIGHT');

  const right = computeTiltState('right');
  assert.equal(right.targetAngleDeg, 25);
  assert.equal(right.activeLed, 'right');
  assert.equal(right.activePin, 'D3');
  assert.equal(right.telemetryDir, 'RIGHT');
});

test('HC-05 one-way telemetry packet matches DIST:xx,DIR:yy format', () => {
  assert.equal(formatTelemetryPacket(35, 'left'), 'DIST:35,DIR:LEFT');
  assert.equal(formatTelemetryPacket(120, 'center'), 'DIST:120,DIR:STRAIGHT');
  assert.equal(formatTelemetryPacket(10, 'right'), 'DIST:10,DIR:RIGHT');
});

test('view mode targets return smooth numeric weights', () => {
  assert.deepEqual(getViewModeTargets('assembled'), { explodeTarget: 0, xrayTarget: 0 });
  assert.deepEqual(getViewModeTargets('xray'), { explodeTarget: 0, xrayTarget: 1 });
  assert.deepEqual(getViewModeTargets('exploded'), { explodeTarget: 1, xrayTarget: 0.35 });
});

test('all 8 hardware components include pinouts and camera presets', () => {
  assert.equal(CANE_COMPONENTS.length, 8);
  const ids = new Set(CANE_COMPONENTS.map((c) => c.id));
  assert.equal(ids.size, 8);

  for (const comp of CANE_COMPONENTS) {
    assert.ok(comp.pinout.length >= 3, `${comp.id} should have pinout details`);
    assert.equal(comp.camera.position.length, 3);
    assert.equal(comp.explodedCamera.position.length, 3);
  }
});
