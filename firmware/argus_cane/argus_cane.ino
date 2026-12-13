// основная прошивка умной трости Argus
// MPU6050 (0x68) and direct left/right LEDs.
// ультразвуковой датчик расстояния RCWL-9610A (HC-SR04)
// виброотклик (PWM D9) и односторонняя Bluetooth телеметрия HC-05 (TX D11)

#include <Wire.h>
#include <SoftwareSerial.h>
#include <MPU6050_light.h>
#include "direction_logic.h"

const int PIN_LED_LEFT = 2;
const int PIN_LED_RIGHT = 3;

// пины ультразвукового датчика расстояния RCWL-9610A (HC-SR04)
const int PIN_TRIG = 5; // сигнал запуска измерения (Trig)
const int PIN_ECHO = 6; // вход эхо-импульса (Echo)

// управление вибромоторчиком (ШИМ через NPN транзистор)
const int PIN_VIBRO = 9;

// пины модуля Bluetooth HC-05 (SoftwareSerial)
// аппаратные пины D0/D1 сохранены для USB отладки (Serial Monitor)
const int BT_RX_PIN = 10; // не используется для приема (односторонняя телеметрия)
const int BT_TX_PIN = 11; // TX Arduino к RX HC-05 через делитель напряжения (1к / 2к)

// пин детектора зарядки (18650 Battery Shield V3, порог АЦП > 512)
const int PIN_CHARGING = A1;

// параметры обнаружения препятствий и виброотклика
const long OBSTACLE_THRESHOLD_CM = 50; // порог дистанции для тактильного сигнала (см)
// 255 рассчитано на готовый 5V модуль вибромотора для Arduino (либо 5V вибромотор через SS8050);
// для голого 3V дискового мотора от шины 5V значение снижают примерно до 150
const int VIBRO_INTENSITY = 255;
const unsigned long VIBRO_PULSE_DURATION_MS = 40; // длительность тактильного импульса

SoftwareSerial btSerial(BT_RX_PIN, BT_TX_PIN);
MPU6050 mpu(Wire);
DirectionClassifier classifier;
Direction lastReportedDir = Direction::CENTER;
bool imuReady = false;
float rollOffset = 0.0f; // программное смещение нуля по крену

unsigned long lastDistanceCheckMs = 0;
const unsigned long DISTANCE_CHECK_INTERVAL_MS = 60;

// переменные автомата состояний виброотклика
unsigned long lastPulseToggle = 0;
bool pulseState = false;
unsigned long pulseIntervalMs = 0;

// переменные и интервал периодической телеметрии
long currentDist = -1;
unsigned long lastTelemetryMs = 0;
const unsigned long TELEMETRY_INTERVAL_MS = 180; // периодичность отправки (150-200 мс)

// переменные детектора зарядки и двойного виброотклика
bool lastChargingState = false;
unsigned long lastChargingSampleMs = 0;
uint8_t chargingHighCount = 0;
const unsigned long CHARGING_SAMPLE_INTERVAL_MS = 20;
const uint8_t CHARGING_DEBOUNCE_SAMPLES = 3;

enum class ChargingVibroState {
  IDLE,
  PULSE_1,
  PAUSE,
  PULSE_2
};

ChargingVibroState chargingVibroState = ChargingVibroState::IDLE;
unsigned long chargingVibroTimer = 0;
const unsigned long CHARGING_PULSE_MS = 60;
const unsigned long CHARGING_PAUSE_MS = 60;

long readDistanceCm() {
  digitalWrite(PIN_TRIG, LOW);
  delayMicroseconds(2);
  digitalWrite(PIN_TRIG, HIGH);
  delayMicroseconds(10);
  digitalWrite(PIN_TRIG, LOW);

  // таймаут 12000 мкс (~2 м): не задерживает цикл опроса IMU и автоматов вибрации дольше 12 мс
  const unsigned long duration = pulseIn(PIN_ECHO, HIGH, 12000);
  constexpr unsigned long ECHO_US_PER_CM = 58;
  // A timeout or a pulse shorter than one reportable centimeter has no valid distance.
  return duration < ECHO_US_PER_CM ? -1 : static_cast<long>(duration / ECHO_US_PER_CM);
}

const char* getDirectionString(Direction dir) {
  switch (dir) {
    case Direction::CENTER: return "CENTER";
    case Direction::LEFT:   return "LEFT";
    case Direction::RIGHT:  return "RIGHT";
    default:                return "CENTER";
  }
}

// трость не принимает команды извне: вибрация и LED управляются только локальными датчиками, Bluetooth используется только для исходящей телеметрии
void sendTelemetry(long distCm, Direction dir) {
  btSerial.print(F("DIST:"));
  btSerial.print(distCm);
  btSerial.print(F(",DIR:"));
  btSerial.println(getDirectionString(dir));
}

void applyDirectionOutputs(Direction dir) {
  digitalWrite(PIN_LED_LEFT, dir == Direction::LEFT ? HIGH : LOW);
  digitalWrite(PIN_LED_RIGHT, dir == Direction::RIGHT ? HIGH : LOW);
}

void updateChargingVibro(unsigned long now) {
  if (chargingVibroState == ChargingVibroState::IDLE) {
    return;
  }

  if (chargingVibroState == ChargingVibroState::PULSE_1) {
    if (now - chargingVibroTimer >= CHARGING_PULSE_MS) {
      analogWrite(PIN_VIBRO, 0);
      chargingVibroState = ChargingVibroState::PAUSE;
      chargingVibroTimer = now;
    }
  } else if (chargingVibroState == ChargingVibroState::PAUSE) {
    if (now - chargingVibroTimer >= CHARGING_PAUSE_MS) {
      analogWrite(PIN_VIBRO, VIBRO_INTENSITY);
      chargingVibroState = ChargingVibroState::PULSE_2;
      chargingVibroTimer = now;
    }
  } else if (chargingVibroState == ChargingVibroState::PULSE_2) {
    if (now - chargingVibroTimer >= CHARGING_PULSE_MS) {
      analogWrite(PIN_VIBRO, 0);
      chargingVibroState = ChargingVibroState::IDLE;
      chargingVibroTimer = now;
      lastPulseToggle = now;
    }
  }
}

void updateVibrationFSM(unsigned long now) {
  if (chargingVibroState != ChargingVibroState::IDLE) {
    return; // не перебиваем сигнал подключения зарядки
  }

  if (pulseIntervalMs == 0) {
    if (pulseState) {
      analogWrite(PIN_VIBRO, 0);
      pulseState = false;
    }
    return;
  }

  if (pulseState) {
    if (now - lastPulseToggle >= VIBRO_PULSE_DURATION_MS) {
      analogWrite(PIN_VIBRO, 0);
      pulseState = false;
      lastPulseToggle = now;
    }
  } else {
    if (now - lastPulseToggle >= pulseIntervalMs) {
      analogWrite(PIN_VIBRO, VIBRO_INTENSITY);
      pulseState = true;
      lastPulseToggle = now;
    }
  }
}

void setup() {
  Serial.begin(9600);
  btSerial.begin(9600);
  btSerial.stopListening(); // отключаем прерывания RX: трость только передает, входящие байты игнорируются
  Wire.begin();
  Wire.setWireTimeout(3000, true); // аппаратный сброс шины I2C при удержании SDA/SCL дольше 3000 мкс (3 мс)

  pinMode(PIN_LED_LEFT, OUTPUT);
  pinMode(PIN_LED_RIGHT, OUTPUT);
  applyDirectionOutputs(Direction::CENTER);

  // настройка ультразвукового датчика расстояния
  pinMode(PIN_TRIG, OUTPUT);
  pinMode(PIN_ECHO, INPUT);
  digitalWrite(PIN_TRIG, LOW);

  // настройка вывода вибромоторчика
  pinMode(PIN_VIBRO, OUTPUT);
  analogWrite(PIN_VIBRO, 0);

  // настройка входа детектора зарядки
  pinMode(PIN_CHARGING, INPUT);

  Serial.println(F("Argus Smart Cane: инициализация..."));

  const byte status = mpu.begin();
  imuReady = status == 0;
  if (!imuReady) {
    Serial.print(F("[WARN] MPU6050 unavailable; direction disabled: "));
    Serial.println(status);
  } else {
    // Keep the cane upright and still for startup calibration.
    Serial.println(F("Calibrating MPU6050..."));
    mpu.calcOffsets();
    float rollSum = 0;
    for (int i = 0; i < 20; i++) {
      mpu.update();
      rollSum += mpu.getAngleX();
      delay(5);
    }
    rollOffset = rollSum / 20.0f;
  }

  Serial.println(F("Готово к работе."));
}

void loop() {
  if (imuReady) {
    mpu.update();
    const float roll = mpu.getAngleX() - rollOffset;
    const Direction currentDir = classifier.classify(roll, millis());

    if (currentDir != lastReportedDir) {
      lastReportedDir = currentDir;
      applyDirectionOutputs(currentDir);

      Serial.print(F("[DIR] "));
      Serial.print(getDirectionString(currentDir));
      Serial.print(F(" | Roll: "));
      Serial.print(roll, 2);
      Serial.println(F(" deg"));
    }
  }

  // опрос RCWL-9610A и пересчет интервала виброотклика
  unsigned long now = millis();
  if (now - lastDistanceCheckMs >= DISTANCE_CHECK_INTERVAL_MS) {
    lastDistanceCheckMs = now;
    currentDist = readDistanceCm();

    if (currentDist > 0 && currentDist <= OBSTACLE_THRESHOLD_CM) {
      pulseIntervalMs = map(constrain(currentDist, 5, 50), 5, 50, 40, 400);
    } else {
      pulseIntervalMs = 0;
    }
  }

  // периодическая отправка телеметрии каждые 180 мс
  if (now - lastTelemetryMs >= TELEMETRY_INTERVAL_MS) {
    lastTelemetryMs = now;
    sendTelemetry(currentDist, lastReportedDir);
  }

  // детекция переднего фронта подключения зарядки с симметричным гистерезисом (3 замера с шагом >= 20 мс)
  if (now - lastChargingSampleMs >= CHARGING_SAMPLE_INTERVAL_MS) {
    lastChargingSampleMs = now;
    bool rawChargingHigh = (analogRead(PIN_CHARGING) > 512);
    if (rawChargingHigh) {
      if (chargingHighCount < CHARGING_DEBOUNCE_SAMPLES) {
        chargingHighCount++;
      }
    } else {
      if (chargingHighCount > 0) {
        chargingHighCount--;
      }
    }

    bool stableChargingState = (chargingHighCount >= CHARGING_DEBOUNCE_SAMPLES);
    if (stableChargingState && !lastChargingState) {
      chargingVibroState = ChargingVibroState::PULSE_1;
      chargingVibroTimer = now;
      analogWrite(PIN_VIBRO, VIBRO_INTENSITY);
    }
    if (stableChargingState) {
      lastChargingState = true;
    } else if (chargingHighCount == 0) {
      lastChargingState = false;
    }
  }

  // обновление конечных автоматов вибрации
  updateChargingVibro(now);
  updateVibrationFSM(now);
}
