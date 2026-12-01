export type ComponentId =
  | 'arduino-nano'
  | 'battery-shield'
  | 'mpu6050'
  | 'hc05-bt'
  | 'vibro-driver'
  | 'power-board'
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
  position: [0.98, 0.83, 1.98],
  target: [0.11, 0.60, 0],
};

export const MOBILE_DEFAULT_CAMERA: CameraViewPreset = {
  position: [0.92, 0.86, 2.55],
  target: [0, 0.60, 0],
};

export const CANE_COMPONENTS: CaneComponentSpec[] = [
  {
    id: 'arduino-nano',
    index: '01',
    name: 'Arduino Nano V3',
    shortName: 'Arduino Nano V3',
    category: 'Контроллер',
    locationLabel: 'Бокс, логическая плата №1',
    purpose: 'Главный микроконтроллер трости, опрашивающий датчики, управляющий виброоткликом, поворотниками и передачей телеметрии.',
    pinout: [
      { pin: 'D2 / D3', signal: 'Светодиоды-поворотники Left / Right (470 Ом)' },
      { pin: 'D5 / D6', signal: 'Сонар HC-SR04 / RCWL-9610A (TRIG / ECHO)' },
      { pin: 'D9 (PWM)', signal: 'ШИМ-управление драйвером вибромотора' },
      { pin: 'D11 (TX)', signal: 'Односторонний UART на HC-05 RXD (9600 baud)' },
      { pin: 'A4 / A5', signal: 'Шина I2C (SDA / SCL) для MPU6050' },
      { pin: 'A1', signal: 'CHARGE_SENSE, подтверждение подключения кабеля' },
    ],
    powerAndSpec: 'Питание 5 В через тумблер. Боковое сервисное окно 14 × 9 мм по листу 07. Тип USB Nano и доступ со штекером уточняются.',
    systemRole: 'Управляет D9 и LED, опрашивает сонар каждые 60 мс и отправляет пакеты DIST/DIR примерно каждые 180 мс.',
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
    locationLabel: 'Рукоять, съёмная крышка',
    purpose: 'Автономный источник стабилизированного питания 5V для всей электроники и контроллер зарядки литий-ионного элемента.',
    pinout: [
      { pin: '5V OUT', signal: 'Общая шина питания Arduino Nano, сонара и HC-05' },
      { pin: 'GND', signal: 'Общая земля схемы и экрана проводов' },
      { pin: 'USB зарядки', signal: 'Торец рукояти, направляющая воронка и тактильная метка' },
      { pin: 'CHG -> A1', signal: 'Сигнал определения подключённой зарядки' },
    ],
    powerAndSpec: 'Один Li‑Ion 18650, номинал 3,7 В. Shield V3 подаёт 5 В через тумблер. Размер платы 98 × 29 мм проектный.',
    systemRole: 'Обслуживаемый отсек питания. Ёмкость банки, тип USB и вариант разъёма 3,5 мм требуют подтверждения.',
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
    locationLabel: 'Бокс, логическая плата №1',
    purpose: '6-осевой гироскоп и акселерометр для распознавания наклонов и поворотов трости при маневрировании.',
    pinout: [
      { pin: 'VCC', signal: 'Питание 5V (встроенный LDO на плате GY-521)' },
      { pin: 'GND', signal: 'Общая земля' },
      { pin: 'SDA -> A4', signal: 'Линия данных I2C' },
      { pin: 'SCL -> A5', signal: 'Линия тактирования I2C' },
    ],
    powerAndSpec: 'Вход в поворот при |крене| ≥ 25°, удержание стороны вплоть до 17° включительно. Разница порогов 8°. Переход подтверждается за 250 мс.',
    systemRole: 'Крен AngleX отсчитывается от калиброванного нуля. При старте трость удерживают неподвижно и вертикально. Ориентацию оси уточняют на образце.',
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
    locationLabel: 'Бокс, логическая плата №1',
    purpose: 'Беспроводной канал строго односторонней передачи телеметрии от трости к Android-смартфону.',
    pinout: [
      { pin: 'VCC / GND', signal: 'Питание 5V и земля' },
      { pin: 'D11 (TX) -> 1 кОм -> RXD', signal: 'Согласование логики 5V -> 3.3V' },
      { pin: 'RXD -> 2 кОм -> GND', signal: 'Нижнее плечо резистивного делителя' },
      { pin: 'TXD / D10', signal: 'Не подключены (строго односторонняя линия)' },
    ],
    powerAndSpec: 'Скорость 9600 baud, пакет «DIST:-1,DIR:CENTER» при отсутствии эха и центральном крене, интервал около 180 мс. Делитель 1 кОм / 2 кОм защищает 3.3V вход модуля.',
    systemRole: 'Передаёт измеренную дистанцию и подтверждённое направление. По проекту антенна обращена от алюминиевой трубы.',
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
    name: 'Двухконтактный вибромотор',
    shortName: 'Вибромотор',
    category: 'Тактильный отклик',
    locationLabel: 'Рукоять, зона хвата',
    purpose: 'Подаёт тактильный сигнал при положительной дистанции до 50 см включительно и при подтверждённом подключении зарядки.',
    pinout: [
      { pin: 'VIBRO−', signal: 'Через разъёмы 26 и 43 на коллектор SS8050' },
      { pin: '+5 V', signal: 'Общая шина после тумблера' },
    ],
    powerAndSpec: 'D9: импульс 40 мс при 255, пауза 40–400 мс. Подключение зарядки: 60 мс импульс, 60 мс пауза, 60 мс импульс с приоритетом над сонаром.',
    systemRole: 'Эксцентрик передаёт отклик в рукоять. Проектный зазор до стенки от 3 мм проверяется с выбранным мотором.',
    isInternal: true,
    camera: {
      position: [0.24, 1.24, -0.28],
      target: [0, 1.23, 0],
    },
    explodedCamera: {
      position: [0.34, 1.32, -0.34],
      target: [0.055, 1.27, 0],
    },
  },
  {
    id: 'power-board',
    index: '06',
    name: 'Силовая плата №2 и ключ вибромотора',
    shortName: 'Силовая плата и ключ',
    category: 'Коммутация',
    locationLabel: 'Бокс, нижняя плата',
    purpose: 'Коммутирует мотор из рукояти и соединяет жгуты с логической платой №1.',
    pinout: [
      { pin: 'D9 → 1 кОм', signal: 'База ключа SS8050, эмиттер на GND, коллектор на VIBRO−' },
      { pin: '1N4007', signal: 'Катод к +5 В, анод к коллектору' },
      { pin: '43', signal: '+5 В, GND, CHARGE_SENSE и VIBRO− от жгута рукояти' },
      { pin: '42 / J1', signal: 'Ввод четырёх жил сонара / перемычка между платами' },
    ],
    powerAndSpec: 'Две платы 70 × 50 × 1,6 мм в ряд, проектный зазор 6 мм. Фильтр 100–470 мкФ по pinout. На листе 09 показан вариант 1000 мкФ.',
    systemRole: 'Отделяет силовую коммутацию от рукояти. Раскладка контактов, фильтр под нагрузкой и высота компонентов остаются проектными.',
    isInternal: true,
    camera: { position: [0.23, 1.00, -0.36], target: [0, 0.87, -0.034] },
    explodedCamera: { position: [0.27, 0.98, -0.49], target: [0.02, 0.83, -0.12] },
  },
  {
    id: 'turn-leds',
    index: '07',
    name: 'Светодиоды-поворотники (D2 / D3)',
    shortName: 'Светодиоды-поворотники',
    category: 'Индикация',
    locationLabel: 'Боковины бокса',
    purpose: 'Предупреждают окружающих пешеходов и водителей о намерении пользователя повернуть влево или вправо.',
    pinout: [
      { pin: 'D2 -> 470 Ом -> LED Left', signal: 'Левый индикатор на боковине, цвет в модели условный' },
      { pin: 'D3 -> 470 Ом -> LED Right', signal: 'Правый индикатор на боковине, цвет в модели условный' },
      { pin: 'GND', signal: 'Катоды обоих индикаторов соединены с GND' },
    ],
    powerAndSpec: 'Прямые выходы по актуальному pinout. D2 горит постоянно для LEFT, D3 для RIGHT, в CENTER оба выключены.',
    systemRole: 'Показывают подтверждённое направление. Стороны и цвета сверяются с физическим образцом.',
    isInternal: false,
    camera: {
      position: [0.24, 1.34, -0.28],
      target: [0, 1.28, 0.015],
    },
    explodedCamera: {
      position: [0.24, 1.40, -0.34],
      target: [0, 1.32, 0.02],
    },
  },
  {
    id: 'sonar-module',
    index: '08',
    name: 'Ультразвуковой датчик HC-SR04 / RCWL-9610A',
    shortName: 'Сонар HC-SR04 / RCWL-9610A',
    category: 'Дальномер',
    locationLabel: 'Над сменным наконечником',
    purpose: 'Измеряет расстояние до препятствий впереди. Четыре жилы проходят через втулки полой трубы к разъёму 42.',
    pinout: [
      { pin: 'VCC (Красный)', signal: 'Питание 5V через внутренний жгут трубы' },
      { pin: 'GND (Чёрный)', signal: 'Земля датчика через внутренний жгут' },
      { pin: 'TRIG (Зелёный) -> D5', signal: 'Импульс запуска измерения 10 мкс' },
      { pin: 'ECHO (Голубой) -> D6', signal: 'Обратный эхо-сигнал дистанции' },
    ],
    powerAndSpec: 'Опрос 60 мс, таймаут 12 мс. Корпус на проектном кронштейне 70 мм, окна Ø16 мм с шагом 26 мм. Высота в рабочем хвате 80–120 мм по листу 14.',
    systemRole: 'P1 телефона при 1–59 см. Вибромотор трости при 1–50 см. Нет эха кодируется как −1. Монтажный угол проверяется в рабочем хвате.',
    isInternal: false,
    camera: {
      position: [0.22, 0.30, -0.36],
      target: [0, 0.11, -0.03],
    },
    explodedCamera: {
      position: [0.28, 0.32, -0.48],
      target: [0, 0.125, -0.12],
    },
  },
  {
    id: 'phone-clip',
    index: '09',
    name: '3D-клипса смартфона + беспроводные наушники',
    shortName: 'Клипса смартфона + наушники',
    category: 'Интерфейс и навигация',
    locationLabel: 'Верхняя треть, лицевая сторона',
    purpose: 'Экран Android-смартфона обращён к пользователю. Задняя камера и сонар направлены вперёд в рабочем хвате.',
    pinout: [
      { pin: 'Bluetooth SPP (9600)', signal: 'Приём одностороннего потока DIST:xx,DIR:yy от HC-05' },
      { pin: 'Bluetooth Audio', signal: 'Вывод голосовых подсказок и навигации в наушники' },
      { pin: 'Камера + GPS', signal: 'Режим «Что передо мной?» и маршруты OpenRouteService' },
    ],
    powerAndSpec: 'Разрезной хомут 50 мм, проектный зазор от бокса 25 мм. Ход шарнира, доступ к камере, кнопкам и портам проверяются с конкретным телефоном и чехлом.',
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
