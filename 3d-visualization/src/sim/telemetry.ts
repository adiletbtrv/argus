export type ViewMode = 'assembled' | 'xray' | 'exploded';

export type TiltDirection = 'left' | 'center' | 'right';

export interface SonarSimulationState {
  distanceCm: number;
  isObstacleAlert: boolean; // < 60 cm -> sonar waves + P1 screen banner
  isVibrationActive: boolean; // < 50 cm -> D9 PWM vibration driver
  vibrationPulseHz: number; // grows from 2 Hz at 50 cm up to 12 Hz at 10 cm
  vibrationIntensity: number; // 0..1 normalized amplitude
  waveSpeed: number; // visual propagation speed for sonar rings
  priorityLabel: 'P1: Стоп, препятствие' | 'Путь свободен';
}

export interface TiltSimulationState {
  direction: TiltDirection;
  targetAngleDeg: number;
  targetAngleRad: number;
  activeLed: 'left' | 'right' | 'none';
  activePin: 'D2' | 'D3' | 'NONE';
  telemetryDir: 'LEFT' | 'STRAIGHT' | 'RIGHT';
  mpuThresholdDeg: number;
  mpuHysteresisDeg: number;
  stepFilterMs: number;
}

export const MIN_DISTANCE_CM = 10;
export const MAX_DISTANCE_CM = 150;
export const OBSTACLE_WAVE_THRESHOLD_CM = 60;
export const VIBRATION_THRESHOLD_CM = 50;
export const TILT_TRIGGER_DEG = 25;
export const TILT_HYSTERESIS_DEG = 17;
export const STEP_FILTER_MS = 250;
export const TELEMETRY_INTERVAL_MS = 180;
export const SONAR_POLL_INTERVAL_MS = 60;
export const SONAR_TIMEOUT_MS = 12;

export function clampDistanceCm(distanceCm: number): number {
  if (!Number.isFinite(distanceCm)) return 100;
  return Math.round(Math.min(MAX_DISTANCE_CM, Math.max(MIN_DISTANCE_CM, distanceCm)));
}

export function computeSonarState(rawDistanceCm: number): SonarSimulationState {
  const distanceCm = clampDistanceCm(rawDistanceCm);
  const isObstacleAlert = distanceCm < OBSTACLE_WAVE_THRESHOLD_CM;
  const isVibrationActive = distanceCm < VIBRATION_THRESHOLD_CM;

  let vibrationIntensity = 0;
  let vibrationPulseHz = 0;

  if (isVibrationActive) {
    // 50 cm -> 0.25 intensity / 2.5 Hz; 10 cm -> 1.0 intensity / 12 Hz
    const proximity = (VIBRATION_THRESHOLD_CM - distanceCm) / (VIBRATION_THRESHOLD_CM - MIN_DISTANCE_CM);
    const clampedProximity = Math.min(1, Math.max(0, proximity));
    vibrationIntensity = Number((0.25 + clampedProximity * 0.75).toFixed(3));
    vibrationPulseHz = Number((2.5 + clampedProximity * 9.5).toFixed(2));
  }

  const waveSpeed = isObstacleAlert
    ? Number((1.1 + ((OBSTACLE_WAVE_THRESHOLD_CM - distanceCm) / OBSTACLE_WAVE_THRESHOLD_CM) * 1.4).toFixed(2))
    : 0;

  return {
    distanceCm,
    isObstacleAlert,
    isVibrationActive,
    vibrationPulseHz,
    vibrationIntensity,
    waveSpeed,
    priorityLabel: isObstacleAlert ? 'P1: Стоп, препятствие' : 'Путь свободен',
  };
}

export function computeTiltState(direction: TiltDirection): TiltSimulationState {
  if (direction === 'left') {
    return {
      direction,
      targetAngleDeg: -TILT_TRIGGER_DEG,
      targetAngleRad: (-TILT_TRIGGER_DEG * Math.PI) / 180,
      activeLed: 'left',
      activePin: 'D2',
      telemetryDir: 'LEFT',
      mpuThresholdDeg: TILT_TRIGGER_DEG,
      mpuHysteresisDeg: TILT_HYSTERESIS_DEG,
      stepFilterMs: STEP_FILTER_MS,
    };
  }

  if (direction === 'right') {
    return {
      direction,
      targetAngleDeg: TILT_TRIGGER_DEG,
      targetAngleRad: (TILT_TRIGGER_DEG * Math.PI) / 180,
      activeLed: 'right',
      activePin: 'D3',
      telemetryDir: 'RIGHT',
      mpuThresholdDeg: TILT_TRIGGER_DEG,
      mpuHysteresisDeg: TILT_HYSTERESIS_DEG,
      stepFilterMs: STEP_FILTER_MS,
    };
  }

  return {
    direction: 'center',
    targetAngleDeg: 0,
    targetAngleRad: 0,
    activeLed: 'none',
    activePin: 'NONE',
    telemetryDir: 'STRAIGHT',
    mpuThresholdDeg: TILT_TRIGGER_DEG,
    mpuHysteresisDeg: TILT_HYSTERESIS_DEG,
    stepFilterMs: STEP_FILTER_MS,
  };
}

export function formatTelemetryPacket(distanceCm: number, direction: TiltDirection): string {
  const clamped = clampDistanceCm(distanceCm);
  const tilt = computeTiltState(direction);
  const distStr = String(clamped).padStart(2, '0');
  return `DIST:${distStr},DIR:${tilt.telemetryDir}`;
}

export function getViewModeTargets(mode: ViewMode): {
  explodeTarget: number;
  xrayTarget: number;
} {
  switch (mode) {
    case 'xray':
      return { explodeTarget: 0, xrayTarget: 1 };
    case 'exploded':
      return { explodeTarget: 1, xrayTarget: 0.35 };
    case 'assembled':
    default:
      return { explodeTarget: 0, xrayTarget: 0 };
  }
}
