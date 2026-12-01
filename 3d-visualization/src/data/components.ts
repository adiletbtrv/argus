export type ComponentId =
  | 'arduino-nano'
  | 'battery-shield'
  | 'mpu6050'
  | 'hc05-bt'
  | 'vibro-driver'
  | 'turn-leds'
  | 'sonar-module'
  | 'phone-clip';

export interface PinConnection {
  pin: string;
  signal: string;
}

export interface CameraViewPreset {
  position: [number, number, number];
  target: [number, number, number];
}

export interface CaneComponentSpec {
  id: ComponentId;
  index: string;
  name: string;
  shortName: string;
  category: string;
  locationLabel: string;
  purpose: string;
  pinout: PinConnection[];
  powerAndSpec: string;
  systemRole: string;
  isInternal: boolean;
  camera: CameraViewPreset;
  explodedCamera: CameraViewPreset;
}

export const DEFAULT_CAMERA: CameraViewPreset = {
  position: [1.02, 0.86, 2.08],
  target: [0.12, 0.66, 0],
};

export const MOBILE_DEFAULT_CAMERA: CameraViewPreset = {
  position: [0.92, 0.86, 2.55],
  target: [0, 0.64, 0],
};

export const CANE_COMPONENTS: CaneComponentSpec[] = [
  {
    id: 'arduino-nano',
    index: '01',
    name: 'Arduino Nano Type-C',
    shortName: 'Arduino Nano Type-C',
    category: 'Контроллер',
    locationLabel: 'Бокс электроники',
    purpose: 'Главный микроконтроллер трости, опрашивающий датчики, управляющий виброоткликом, поворотниками и передачей телеметрии.',
    pinout: [
      { pin: 'D2 / D3', signal: 'Светодиоды-поворотники Left / Right (470 Ом)' },
      { pin: 'D5 / D6', signal: 'Сонар HC-SR04 / RCWL-9610A (TRIG / ECHO)' },
      { pin: 'D9 (PWM)', signal: 'ШИМ-управление драйвером вибромотора' },
      { pin: 'D11 (TX)', signal: 'Односторонний UART на HC-05 RXD (9600 baud)' },
      { pin: 'A4 / A5', signal: 'Шина I2C (SDA / SCL) для MPU6050' },
      { pin: 'A1', signal: 'Детектор режима зарядки батареи' },
    ],
    powerAndSpec: 'Питание 5V от Battery Shield V3, прошивка через USB-C, неблокирующий цикл опроса датчиков.',
    systemRole: 'Центральный узел реального времени: формирует тактильные предупреждения без задержек и отправляет пакеты DIST/DIR на смартфон.',
    isInternal: true,
    camera: {
      position: [-0.26, 1.02, -0.34],
      target: [0, 0.99, -0.055],
    },
    explodedCamera: {
      position: [-0.34, 1.06, -0.44],
      target: [0, 1.01, -0.14],
    },
  },
  {
    id: 'battery-shield',
    index: '02',
    name: '18650 Battery Shield V3 + аккумулятор 18650',
    shortName: 'Battery Shield V3 + 18650',
    category: 'Питание',
    locationLabel: 'Бокс электроники',
    purpose: 'Автономный источник стабилизированного питания 5V для всей электроники и контроллер зарядки литий-ионного элемента.',
    pinout: [
      { pin: '5V OUT', signal: 'Общая шина питания Arduino Nano, сонара и HC-05' },
      { pin: 'GND', signal: 'Общая земля схемы и экрана проводов' },
      { pin: 'USB-C IN', signal: 'Внешняя зарядка 5V (доступна через вырез в боксе)' },
      { pin: 'CHG -> A1', signal: 'Сигнал определения подключённой зарядки' },
    ],
    powerAndSpec: 'Аккумулятор Li-Ion 18650 (3.7V, 3000 мАч), встроенный повышающий преобразователь 5V и защита от переразряда.',
    systemRole: 'Обеспечивает многочасовую автономную работу трости и простую подзарядку стандартным кабелем USB-C.',
    isInternal: true,
    camera: {
      position: [0.30, 0.95, -0.34],
      target: [0.0, 0.93, -0.05],
    },
    explodedCamera: {
      position: [0.42, 0.96, -0.42],
      target: [0.06, 0.93, -0.12],
    },
  },
  {
    id: 'mpu6050',
    index: '03',
    name: 'MPU6050 (GY-521)',
    shortName: 'MPU6050 (GY-521)',
    category: 'Инерциальный датчик',
    locationLabel: 'Бокс электроники',
    purpose: '6-осевой гироскоп и акселерометр для распознавания наклонов и поворотов трости при маневрировании.',
    pinout: [
      { pin: 'VCC', signal: 'Питание 5V (встроенный LDO на плате GY-521)' },
      { pin: 'GND', signal: 'Общая земля' },
      { pin: 'SDA -> A4', signal: 'Линия данных I2C' },
      { pin: 'SCL -> A5', signal: 'Линия тактирования I2C' },
    ],
    powerAndSpec: 'Порог срабатывания поворота > 25°, гистерезис 17°, цифровой фильтр шагов 250 мс против ложных срабатываний.',
    systemRole: 'Автоматически включает левый или правый светодиод-поворотник и передает направление DIR в телеметрии на смартфон.',
    isInternal: true,
    camera: {
      position: [-0.24, 0.92, -0.30],
      target: [-0.015, 0.89, -0.055],
    },
    explodedCamera: {
      position: [-0.38, 0.92, -0.34],
      target: [-0.09, 0.89, -0.11],
    },
  },
  {
    id: 'hc05-bt',
    index: '04',
    name: 'HC-05 Bluetooth + делитель (1 кОм / 2 кОм)',
    shortName: 'HC-05 Bluetooth + делитель',
    category: 'Телеметрия',
    locationLabel: 'Бокс электроники',
    purpose: 'Беспроводной канал строго односторонней передачи телеметрии от трости к Android-смартфону.',
    pinout: [
      { pin: 'VCC / GND', signal: 'Питание 5V и земля' },
      { pin: 'D11 (TX) -> 1 кОм -> RXD', signal: 'Согласование логики 5V -> 3.3V' },
      { pin: 'RXD -> 2 кОм -> GND', signal: 'Нижнее плечо резистивного делителя' },
      { pin: 'TXD / D10', signal: 'Не подключены (строго односторонняя линия)' },
    ],
    powerAndSpec: 'Скорость 9600 baud, пакет «DIST:xx,DIR:yy» каждые 180 мс. Делитель 1 кОм / 2 кОм защищает 3.3V вход модуля.',
    systemRole: 'Передает дистанцию до препятствия и направление наклона в приложение Argus для голосовых подсказок в наушниках.',
    isInternal: true,
    camera: {
      position: [0.25, 0.91, -0.30],
      target: [0.015, 0.89, -0.055],
    },
    explodedCamera: {
      position: [0.38, 0.92, -0.34],
      target: [0.095, 0.89, -0.11],
    },
  },
  {
    id: 'vibro-driver',
    index: '05',
    name: 'Драйвер вибромотора (SS8050 + 1N4007)',
    shortName: 'Драйвер вибромотора',
    category: 'Тактильный отклик',
    locationLabel: 'Верхняя ручка',
    purpose: 'Генерирует понятную тактильную вибрацию в рукоятке при приближении к препятствию ближе 50 см.',
    pinout: [
      { pin: 'D9 (PWM) -> 1 кОм -> Base', signal: 'Токоограничивающий резистор базы SS8050' },
      { pin: 'Collector -> Motor (-)', signal: 'Силовой ключ нижнего плеча (NPN SS8050)' },
      { pin: '1N4007 (параллельно мотору)', signal: 'Защитный диод от выбросов самоиндукции' },
      { pin: '5V -> Motor (+)', signal: 'Питание 2-пинового DC-вибромотора' },
    ],
    powerAndSpec: 'ШИМ на D9, частота пульсации плавно нарастает от 2.5 Гц (50 см) до 12 Гц (10 см).',
    systemRole: 'Обеспечивает мгновенный бесшумный отклик в ладонь пользователя даже на шумной улице.',
    isInternal: true,
    camera: {
      position: [0.24, 1.24, 0.28],
      target: [0, 1.23, 0],
    },
    explodedCamera: {
      position: [0.34, 1.32, 0.34],
      target: [0.055, 1.27, 0],
    },
  },
  {
    id: 'turn-leds',
    index: '06',
    name: 'Светодиоды-поворотники (D2 / D3)',
    shortName: 'Светодиоды-поворотники',
    category: 'Индикация',
    locationLabel: 'Верхняя ручка',
    purpose: 'Предупреждают окружающих пешеходов и водителей о намерении пользователя повернуть влево или вправо.',
    pinout: [
      { pin: 'D2 -> 470 Ом -> LED Left', signal: 'Левый зелёный светодиод в ручке' },
      { pin: 'D3 -> 470 Ом -> LED Right', signal: 'Правый янтарный светодиод в ручке' },
      { pin: 'GND', signal: 'Общий катод обоих индикаторов' },
    ],
    powerAndSpec: 'Прямое подключение к пинам Arduino без дешифратора 74HC138 — убран ради компактности бокса под тонкую трубу.',
    systemRole: 'Повышает безопасность в потоке людей и на переходах при активации наклона > 25°.',
    isInternal: false,
    camera: {
      position: [0.0, 1.34, 0.32],
      target: [0, 1.28, 0.015],
    },
    explodedCamera: {
      position: [0.0, 1.40, 0.38],
      target: [0, 1.32, 0.02],
    },
  },
  {
    id: 'sonar-module',
    index: '07',
    name: 'Ультразвуковой датчик HC-SR04 / RCWL-9610A',
    shortName: 'Сонар HC-SR04 / RCWL-9610A',
    category: 'Дальномер',
    locationLabel: 'Нижняя треть трубы',
    purpose: 'Измеряет расстояние до препятствий спереди на уровне пояса и ног, передавая данные по 4 проводам внутри полой трубы.',
    pinout: [
      { pin: 'VCC (Красный)', signal: 'Питание 5V через внутренний жгут трубы' },
      { pin: 'GND (Чёрный)', signal: 'Земля датчика через внутренний жгут' },
      { pin: 'TRIG (Зелёный) -> D5', signal: 'Импульс запуска измерения 10 мкс' },
      { pin: 'ECHO (Голубой) -> D6', signal: 'Обратный эхо-сигнал дистанции' },
    ],
    powerAndSpec: 'Опрос каждые 60 мс, аппаратный таймаут 12 мс (дальность ~2 м). Клипсовый обтекаемый корпус спереди на красной зоне.',
    systemRole: 'Первичный сенсор обнаружения препятствий: при < 60 см активирует статус P1, а при < 50 см — пульсирующую вибрацию.',
    isInternal: false,
    camera: {
      position: [0.28, 0.42, 0.42],
      target: [0, 0.35, 0.03],
    },
    explodedCamera: {
      position: [0.34, 0.42, 0.50],
      target: [0, 0.35, 0.08],
    },
  },
  {
    id: 'phone-clip',
    index: '08',
    name: '3D-клипса смартфона + беспроводные наушники',
    shortName: 'Клипса смартфона + наушники',
    category: 'Интерфейс и навигация',
    locationLabel: 'Верхняя треть, лицевая сторона',
    purpose: 'Фиксирует Android-смартфон экраном и камерой по ходу движения для работы Eyes-Free интерфейса Argus и аудиоподсказок.',
    pinout: [
      { pin: 'Bluetooth SPP (9600)', signal: 'Приём одностороннего потока DIST:xx,DIR:yy от HC-05' },
      { pin: 'Bluetooth Audio', signal: 'Вывод голосовых подсказок и навигации в наушники' },
      { pin: 'Камера + GPS', signal: 'Режим «Что передо мной?» и маршруты OpenRouteService' },
    ],
    powerAndSpec: 'Переносит голос, навигацию (OpenRouteService) и камеру на обычный Android-телефон, снижая стоимость комплекта до 4 900–6 500 сом против £849 у WeWALK.',
    systemRole: 'Обеспечивает доступный, понятный Eyes-Free интерфейс с двумя крупными кнопками и мгновенным голосовым оповещением P1.',
    isInternal: false,
    camera: {
      position: [0.34, 1.09, 0.44],
      target: [0.03, 1.04, 0.085],
    },
    explodedCamera: {
      position: [0.42, 1.12, 0.54],
      target: [0.05, 1.05, 0.14],
    },
  },
];

export const COMPONENT_BY_ID: Record<ComponentId, CaneComponentSpec> = CANE_COMPONENTS.reduce(
  (acc, item) => {
    acc[item.id] = item;
    return acc;
  },
  {} as Record<ComponentId, CaneComponentSpec>,
);
