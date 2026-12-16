import * as THREE from 'three';
import type { Language } from '../language';
import type { TiltDirection } from '../sim/telemetry';

interface PhoneScreenState {
  distanceCm: number | null;
  direction: TiltDirection;
}

export interface ProceduralTextureSet {
  phoneCanvas: HTMLCanvasElement;
  phoneTexture: THREE.CanvasTexture;
  redReflectiveMap: THREE.CanvasTexture;
  redReflectiveBump: THREE.CanvasTexture;
  gripBumpMap: THREE.CanvasTexture;
  printLayerBumpMap: THREE.CanvasTexture;
  batteryWrapMap: THREE.CanvasTexture;
  arduinoSilkMap: THREE.CanvasTexture;
  mpuSilkMap: THREE.CanvasTexture;
  hc05SilkMap: THREE.CanvasTexture;
  sonarMeshMap: THREE.CanvasTexture;
  contactShadowMap: THREE.CanvasTexture;
  ledHaloMap: THREE.CanvasTexture;
  updatePhoneScreen: (packet: string | null) => void;
  dispose: () => void;
}

function drawRoundedRect(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  w: number,
  h: number,
  r: number,
) {
  ctx.beginPath();
  ctx.moveTo(x + r, y);
  ctx.arcTo(x + w, y, x + w, y + h, r);
  ctx.arcTo(x + w, y + h, x, y + h, r);
  ctx.arcTo(x, y + h, x, y, r);
  ctx.arcTo(x, y, x + w, y, r);
  ctx.closePath();
}

const PHONE_SCREEN_WIDTH = 412;
const PHONE_SCREEN_HEIGHT = 860;
const ROBOTO = 'Roboto, Arial, sans-serif';

const PHONE_COPY = {
  en: {
    directions: { left: 'LEFT', center: 'STRAIGHT', right: 'RIGHT' },
    cm: 'CM',
    demo: 'Demo',
    mock: 'Mock',
    route: 'Voice directions',
    routeDetail: ['Tap anywhere', 'and say the address'],
    obstacles: 'What’s ahead?',
    obstaclesDetail: ['Tap to describe obstacles', 'from a single frame'],
  },
  ru: {
    directions: { left: 'ЛЕВО', center: 'ПРЯМО', right: 'ПРАВО' },
    cm: 'СМ',
    demo: 'Демо',
    mock: 'Mock',
    route: 'Маршрут голосом',
    routeDetail: ['Нажмите в любую область', 'и назовите адрес'],
    obstacles: 'Что передо мной?',
    obstaclesDetail: ['Нажмите для описания', 'препятствий по одному кадру'],
  },
  ky: {
    directions: { left: 'СОЛГО', center: 'ТҮЗ', right: 'ОҢГО' },
    cm: 'СМ',
    demo: 'Демо',
    mock: 'Сыноо',
    route: 'Үн менен багыт алуу',
    routeDetail: ['Экрандын каалаган жерин басып,', 'даректи айтыңыз'],
    obstacles: 'Алдыда эмне бар?',
    obstaclesDetail: ['Бир кадрдагы тоскоолдуктарды', 'сүрөттөө үчүн басыңыз'],
  },
} satisfies Record<Language, { directions: Record<TiltDirection, string>; cm: string; demo: string; mock: string;
  route: string; routeDetail: string[]; obstacles: string; obstaclesDetail: string[] }>;

function drawPhonePanel(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  width: number,
  height: number,
  radius: number,
  background: string,
  border?: { color: string; width: number },
) {
  ctx.fillStyle = background;
  drawRoundedRect(ctx, x, y, width, height, radius);
  ctx.fill();
  if (border) {
    const inset = border.width / 2;
    drawRoundedRect(ctx, x + inset, y + inset, width - border.width, height - border.width, radius - inset);
    ctx.lineWidth = border.width;
    ctx.strokeStyle = border.color;
    ctx.stroke();
  }
}

function renderPhoneUI(canvas: HTMLCanvasElement, state: PhoneScreenState, copy: (typeof PHONE_COPY)[Language]) {
  const ctx = canvas.getContext('2d');
  if (!ctx) return;

  const width = PHONE_SCREEN_WIDTH;
  const height = PHONE_SCREEN_HEIGHT;
  const sidePadding = 14;
  const sectionGap = 12;
  const contentWidth = width - sidePadding * 2;

  ctx.setTransform(canvas.width / width, 0, 0, canvas.height / height, 0, 0);
  ctx.fillStyle = '#0a0e14';
  ctx.fillRect(0, 0, width, height);
  ctx.textAlign = 'center';
  ctx.textBaseline = 'middle';

  // Match the idle EyesFreeScreen layout, with mock cane telemetry in the projector bar.
  const distance = state.distanceCm;
  const badges = [
    {
      label: distance === null ? '--' : `${distance <= 0 ? '> 200' : distance} ${copy.cm}`,
      background: distance === null ? '#1e293b' : distance <= 0 ? '#14532d' : distance < 60 ? '#b91c1c' : '#166534',
      color: '#ffffff', font: `900 18px ${ROBOTO}`, padding: 10, height: 44,
    },
    {
      label: copy.directions[state.direction],
      background: '#1e293b', color: '#f8fafc', font: `700 14px ${ROBOTO}`, padding: 8, height: 40,
    },
    {
      label: copy.mock.toUpperCase(),
      background: '#0f766e', color: '#ffffff', font: `700 13px ${ROBOTO}`, padding: 8, height: 38,
    },
    {
      label: copy.demo,
      background: '#1e293b', color: '#f8fafc', font: `700 14px ${ROBOTO}`, padding: 12, height: 48,
    },
    {
      label: copy.mock,
      background: '#0f766e', color: '#f8fafc', font: `700 14px ${ROBOTO}`, padding: 12, height: 48,
    },
  ];
  const stripHeight = 64;
  const stripInnerWidth = contentWidth - 20;
  const badgeGap = 6;
  const badgeWidths = badges.map(({ font, label, padding }) => {
    ctx.font = font;
    return ctx.measureText(label).width + padding * 2;
  });
  // Font fallbacks can be wider than Android's Roboto. Preserve all five labels at the longest distance.
  const naturalBadgeWidth = badgeWidths.reduce((sum, badgeWidth) => sum + badgeWidth, 0);
  const availableBadgeWidth = stripInnerWidth - badges.length * badgeGap;
  const badgeScale = Math.min(1, availableBadgeWidth / naturalBadgeWidth);
  const spacerWidth = availableBadgeWidth - naturalBadgeWidth * badgeScale;

  drawPhonePanel(ctx, sidePadding, sectionGap, contentWidth, stripHeight, 16, '#111827', {
    color: '#334155', width: 1,
  });
  let badgeX = sidePadding + 10;
  badges.forEach((badge, index) => {
    if (index === 3) badgeX += spacerWidth + badgeGap;
    const badgeWidth = badgeWidths[index] * badgeScale;
    const badgeY = sectionGap + (stripHeight - badge.height) / 2;
    drawPhonePanel(ctx, badgeX, badgeY, badgeWidth, badge.height, 10, badge.background);
    ctx.font = badge.font;
    ctx.fillStyle = badge.color;
    ctx.fillText(badge.label, badgeX + badgeWidth / 2, badgeY + badge.height / 2, badgeWidth - 8);
    badgeX += badgeWidth + badgeGap;
  });

  const actionHeight = (height - sectionGap * 4 - stripHeight) / 2;
  const actions = [
    {
      title: copy.route,
      detail: copy.routeDetail,
      background: '#101e42', border: '#60a5fa', headingColor: '#f8fafc', detailColor: '#e0e7ff',
      detailSize: 17,
    },
    {
      title: copy.obstacles,
      detail: copy.obstaclesDetail,
      background: '#0d3b3e', border: '#2dd4bf', headingColor: '#f0fdfa', detailColor: '#ccfbf1',
      detailSize: 20,
    },
  ];
  actions.forEach((action, index) => {
    const y = sectionGap * 2 + stripHeight + index * (actionHeight + sectionGap);
    drawPhonePanel(ctx, sidePadding, y, contentWidth, actionHeight, 24, action.background, {
      color: action.border, width: 2,
    });

    const headingHeight = 34;
    const lineHeight = 26;
    const textHeight = headingHeight + sectionGap + action.detail.length * lineHeight;
    const textY = y + (actionHeight - textHeight) / 2;
    ctx.fillStyle = action.headingColor;
    ctx.font = `700 28px ${ROBOTO}`;
    const maxTextWidth = contentWidth - 20;
    ctx.fillText(action.title, width / 2, textY + headingHeight / 2, maxTextWidth);

    ctx.fillStyle = action.detailColor;
    ctx.font = `500 ${action.detailSize}px ${ROBOTO}`;
    action.detail.forEach((line, lineIndex) => {
      ctx.fillText(line, width / 2, textY + headingHeight + sectionGap + (lineIndex + 0.5) * lineHeight, maxTextWidth);
    });
  });
}

function createRedReflectiveTextures(maxAnisotropy: number) {
  const colorCanvas = document.createElement('canvas');
  colorCanvas.width = 256;
  colorCanvas.height = 256;
  const cCtx = colorCanvas.getContext('2d')!;

  const bumpCanvas = document.createElement('canvas');
  bumpCanvas.width = 256;
  bumpCanvas.height = 256;
  const bCtx = bumpCanvas.getContext('2d')!;

  cCtx.fillStyle = '#dc2626';
  cCtx.fillRect(0, 0, 256, 256);
  bCtx.fillStyle = '#808080';
  bCtx.fillRect(0, 0, 256, 256);

  // Micro-prismatic diamond reflective pattern
  const step = 16;
  for (let y = 0; y < 256; y += step) {
    for (let x = 0; x < 256; x += step) {
      const alt = ((x / step) + (y / step)) % 2 === 0;
      cCtx.fillStyle = alt ? '#ef4444' : '#b91c1c';
      cCtx.beginPath();
      cCtx.moveTo(x + step / 2, y);
      cCtx.lineTo(x + step, y + step / 2);
      cCtx.lineTo(x + step / 2, y + step);
      cCtx.lineTo(x, y + step / 2);
      cCtx.closePath();
      cCtx.fill();

      bCtx.fillStyle = alt ? '#d0d0d0' : '#4a4a4a';
      bCtx.beginPath();
      bCtx.moveTo(x + step / 2, y + 1);
      bCtx.lineTo(x + step - 1, y + step / 2);
      bCtx.lineTo(x + step / 2, y + step - 1);
      bCtx.lineTo(x + 1, y + step / 2);
      bCtx.closePath();
      bCtx.fill();
    }
  }

  const redReflectiveMap = new THREE.CanvasTexture(colorCanvas);
  redReflectiveMap.colorSpace = THREE.SRGBColorSpace;
  redReflectiveMap.wrapS = THREE.RepeatWrapping;
  redReflectiveMap.wrapT = THREE.RepeatWrapping;
  redReflectiveMap.repeat.set(2, 4);
  redReflectiveMap.anisotropy = maxAnisotropy;

  const redReflectiveBump = new THREE.CanvasTexture(bumpCanvas);
  redReflectiveBump.wrapS = THREE.RepeatWrapping;
  redReflectiveBump.wrapT = THREE.RepeatWrapping;
  redReflectiveBump.repeat.set(2, 4);

  return { redReflectiveMap, redReflectiveBump };
}

function createGripBumpMap(): THREE.CanvasTexture {
  const canvas = document.createElement('canvas');
  canvas.width = 256;
  canvas.height = 256;
  const ctx = canvas.getContext('2d')!;
  ctx.fillStyle = '#787878';
  ctx.fillRect(0, 0, 256, 256);

  // Subtle tactile dot/rib grip micro-relief
  for (let y = 0; y < 256; y += 8) {
    ctx.fillStyle = y % 16 === 0 ? '#a8a8a8' : '#585858';
    ctx.fillRect(0, y, 256, 3);
    for (let x = 0; x < 256; x += 8) {
      ctx.fillStyle = '#c8c8c8';
      ctx.beginPath();
      ctx.arc(x + ((y / 8) % 2) * 4, y + 4, 1.8, 0, Math.PI * 2);
      ctx.fill();
    }
  }
  const tex = new THREE.CanvasTexture(canvas);
  tex.wrapS = THREE.RepeatWrapping;
  tex.wrapT = THREE.RepeatWrapping;
  tex.repeat.set(3, 6);
  return tex;
}

function createPrintLayerBumpMap(): THREE.CanvasTexture {
  const canvas = document.createElement('canvas');
  canvas.width = 128;
  canvas.height = 128;
  const ctx = canvas.getContext('2d')!;
  ctx.fillStyle = '#808080';
  ctx.fillRect(0, 0, 128, 128);
  for (let y = 0; y < 128; y += 4) {
    ctx.fillStyle = '#9a9a9a';
    ctx.fillRect(0, y, 128, 2);
    ctx.fillStyle = '#686868';
    ctx.fillRect(0, y + 2, 128, 2);
  }
  const tex = new THREE.CanvasTexture(canvas);
  tex.wrapS = THREE.RepeatWrapping;
  tex.wrapT = THREE.RepeatWrapping;
  tex.repeat.set(2, 6);
  return tex;
}

function createBatteryWrapMap(maxAnisotropy: number): THREE.CanvasTexture {
  const canvas = document.createElement('canvas');
  canvas.width = 512;
  canvas.height = 256;
  const ctx = canvas.getContext('2d')!;

  ctx.fillStyle = '#0284c7';
  ctx.fillRect(0, 0, 512, 256);

  // Subtle brushed gradient band
  const grad = ctx.createLinearGradient(0, 0, 0, 256);
  grad.addColorStop(0, '#0369a1');
  grad.addColorStop(0.5, '#0ea5e9');
  grad.addColorStop(1, '#0369a1');
  ctx.fillStyle = grad;
  ctx.fillRect(0, 0, 512, 256);

  // White technical stripe
  ctx.fillStyle = '#f8fafc';
  ctx.fillRect(0, 34, 512, 10);
  ctx.fillRect(0, 212, 512, 10);

  ctx.fillStyle = '#ffffff';
  ctx.font = '700 34px "JetBrains Mono", monospace';
  ctx.textAlign = 'center';
  ctx.textBaseline = 'middle';
  ctx.fillText('INR18650 · 3.7V', 256, 106);

  ctx.fillStyle = '#e0f2fe';
  ctx.font = '500 24px "JetBrains Mono", monospace';
  ctx.fillText('18650 Li-Ion  +  -', 256, 156);

  const tex = new THREE.CanvasTexture(canvas);
  tex.colorSpace = THREE.SRGBColorSpace;
  tex.anisotropy = maxAnisotropy;
  return tex;
}

function createArduinoSilkMap(maxAnisotropy: number): THREE.CanvasTexture {
  const canvas = document.createElement('canvas');
  canvas.width = 256;
  canvas.height = 512;
  const ctx = canvas.getContext('2d')!;

  ctx.fillStyle = '#0f4c81';
  ctx.fillRect(0, 0, 256, 512);

  // Copper traces
  ctx.strokeStyle = '#1d6fa5';
  ctx.lineWidth = 3;
  for (let i = 0; i < 15; i++) {
    const y = 55 + i * 28;
    ctx.beginPath();
    ctx.moveTo(22, y);
    ctx.lineTo(80, y);
    ctx.lineTo(108, y + 8);
    ctx.stroke();

    ctx.beginPath();
    ctx.moveTo(234, y);
    ctx.lineTo(176, y);
    ctx.lineTo(148, y - 8);
    ctx.stroke();

    // Gold solder pads
    ctx.fillStyle = '#e5b94c';
    ctx.beginPath();
    ctx.arc(22, y, 7, 0, Math.PI * 2);
    ctx.arc(234, y, 7, 0, Math.PI * 2);
    ctx.fill();
  }

  // White silkscreen border & text
  ctx.strokeStyle = 'rgba(255,255,255,0.75)';
  ctx.lineWidth = 3;
  ctx.strokeRect(10, 10, 236, 492);

  ctx.fillStyle = '#ffffff';
  ctx.font = '700 22px "JetBrains Mono", monospace';
  ctx.textAlign = 'center';
  ctx.fillText('NANO V3', 128, 125);
  ctx.font = '500 16px "JetBrains Mono", monospace';
  ctx.fillText('TYPE-C', 128, 152);
  ctx.fillText('D2 D3 D5 D6 D9', 128, 456);

  const tex = new THREE.CanvasTexture(canvas);
  tex.colorSpace = THREE.SRGBColorSpace;
  tex.anisotropy = maxAnisotropy;
  return tex;
}

function createMpuSilkMap(maxAnisotropy: number): THREE.CanvasTexture {
  const canvas = document.createElement('canvas');
  canvas.width = 256;
  canvas.height = 256;
  const ctx = canvas.getContext('2d')!;

  ctx.fillStyle = '#1e40af';
  ctx.fillRect(0, 0, 256, 256);

  ctx.strokeStyle = '#ffffff';
  ctx.lineWidth = 4;
  ctx.strokeRect(10, 10, 236, 236);

  // X and Y axis arrows
  ctx.beginPath();
  ctx.moveTo(56, 72);
  ctx.lineTo(126, 72);
  ctx.moveTo(116, 62);
  ctx.lineTo(126, 72);
  ctx.lineTo(116, 82);
  ctx.moveTo(56, 72);
  ctx.lineTo(56, 142);
  ctx.moveTo(46, 132);
  ctx.lineTo(56, 142);
  ctx.lineTo(66, 132);
  ctx.stroke();

  ctx.fillStyle = '#ffffff';
  ctx.font = '700 24px "JetBrains Mono", monospace';
  ctx.fillText('X', 136, 80);
  ctx.fillText('Y', 48, 170);
  ctx.font = '700 22px "JetBrains Mono", monospace';
  ctx.fillText('GY-521', 110, 206);
  ctx.font = '500 18px "JetBrains Mono", monospace';
  ctx.fillText('MPU6050', 110, 232);

  const tex = new THREE.CanvasTexture(canvas);
  tex.colorSpace = THREE.SRGBColorSpace;
  tex.anisotropy = maxAnisotropy;
  return tex;
}

function createHc05SilkMap(maxAnisotropy: number): THREE.CanvasTexture {
  const canvas = document.createElement('canvas');
  canvas.width = 256;
  canvas.height = 384;
  const ctx = canvas.getContext('2d')!;

  ctx.fillStyle = '#15803d';
  ctx.fillRect(0, 0, 256, 384);

  // Gold meander Bluetooth 2.4GHz PCB trace antenna at top
  ctx.strokeStyle = '#facc15';
  ctx.lineWidth = 10;
  ctx.beginPath();
  ctx.moveTo(32, 96);
  ctx.lineTo(32, 28);
  ctx.lineTo(76, 28);
  ctx.lineTo(76, 82);
  ctx.lineTo(120, 82);
  ctx.lineTo(120, 28);
  ctx.lineTo(164, 28);
  ctx.lineTo(164, 82);
  ctx.lineTo(208, 82);
  ctx.lineTo(208, 28);
  ctx.stroke();

  ctx.fillStyle = '#ffffff';
  ctx.font = '700 26px "JetBrains Mono", monospace';
  ctx.textAlign = 'center';
  ctx.fillText('HC-05 BT', 128, 294);
  ctx.font = '500 18px "JetBrains Mono", monospace';
  ctx.fillText('RXD 3.3V', 128, 330);

  const tex = new THREE.CanvasTexture(canvas);
  tex.colorSpace = THREE.SRGBColorSpace;
  tex.anisotropy = maxAnisotropy;
  return tex;
}

function createSonarMeshMap(maxAnisotropy: number): THREE.CanvasTexture {
  const canvas = document.createElement('canvas');
  canvas.width = 256;
  canvas.height = 256;
  const ctx = canvas.getContext('2d')!;

  ctx.fillStyle = '#1e293b';
  ctx.fillRect(0, 0, 256, 256);

  // Metallic concentric transducer mesh screen
  ctx.strokeStyle = '#94a3b8';
  ctx.lineWidth = 3;
  for (let i = 0; i < 256; i += 14) {
    ctx.beginPath();
    ctx.moveTo(i, 0);
    ctx.lineTo(i, 256);
    ctx.stroke();

    ctx.beginPath();
    ctx.moveTo(0, i);
    ctx.lineTo(256, i);
    ctx.stroke();
  }

  // Dark acoustic core ring
  const grad = ctx.createRadialGradient(128, 128, 12, 128, 128, 120);
  grad.addColorStop(0, 'rgba(15,23,42,0.75)');
  grad.addColorStop(0.55, 'rgba(15,23,42,0.25)');
  grad.addColorStop(1, 'rgba(226,232,240,0.45)');
  ctx.fillStyle = grad;
  ctx.fillRect(0, 0, 256, 256);

  const tex = new THREE.CanvasTexture(canvas);
  tex.colorSpace = THREE.SRGBColorSpace;
  tex.anisotropy = maxAnisotropy;
  return tex;
}

function createContactShadowMap(): THREE.CanvasTexture {
  const canvas = document.createElement('canvas');
  canvas.width = 256;
  canvas.height = 256;
  const ctx = canvas.getContext('2d')!;

  const grad = ctx.createRadialGradient(128, 128, 8, 128, 128, 124);
  grad.addColorStop(0, 'rgba(15, 23, 42, 0.42)');
  grad.addColorStop(0.32, 'rgba(15, 23, 42, 0.22)');
  grad.addColorStop(0.68, 'rgba(15, 23, 42, 0.06)');
  grad.addColorStop(1, 'rgba(15, 23, 42, 0.0)');
  ctx.fillStyle = grad;
  ctx.fillRect(0, 0, 256, 256);

  return new THREE.CanvasTexture(canvas);
}

function createLedHaloMap(): THREE.CanvasTexture {
  const canvas = document.createElement('canvas');
  canvas.width = 128;
  canvas.height = 128;
  const ctx = canvas.getContext('2d')!;
  const grad = ctx.createRadialGradient(64, 64, 4, 64, 64, 60);
  grad.addColorStop(0, 'rgba(255,255,255,0.95)');
  grad.addColorStop(0.35, 'rgba(255,255,255,0.45)');
  grad.addColorStop(1, 'rgba(255,255,255,0.0)');
  ctx.fillStyle = grad;
  ctx.fillRect(0, 0, 128, 128);
  return new THREE.CanvasTexture(canvas);
}

export function createProceduralTextures(maxAnisotropy: number, language: Language): ProceduralTextureSet {
  const phoneCopy = PHONE_COPY[language];
  const phoneCanvas = document.createElement('canvas');
  phoneCanvas.width = PHONE_SCREEN_WIDTH * 2;
  phoneCanvas.height = PHONE_SCREEN_HEIGHT * 2;

  const initialPhoneState: PhoneScreenState = {
    distanceCm: null,
    direction: 'center',
  };
  renderPhoneUI(phoneCanvas, initialPhoneState, phoneCopy);

  const phoneTexture = new THREE.CanvasTexture(phoneCanvas);
  phoneTexture.colorSpace = THREE.SRGBColorSpace;
  phoneTexture.anisotropy = maxAnisotropy;

  const { redReflectiveMap, redReflectiveBump } = createRedReflectiveTextures(maxAnisotropy);
  const gripBumpMap = createGripBumpMap();
  const printLayerBumpMap = createPrintLayerBumpMap();
  const batteryWrapMap = createBatteryWrapMap(maxAnisotropy);
  const arduinoSilkMap = createArduinoSilkMap(maxAnisotropy);
  const mpuSilkMap = createMpuSilkMap(maxAnisotropy);
  const hc05SilkMap = createHc05SilkMap(maxAnisotropy);
  const sonarMeshMap = createSonarMeshMap(maxAnisotropy);
  const contactShadowMap = createContactShadowMap();
  const ledHaloMap = createLedHaloMap();

  let lastPacket: string | null = null;
  const updatePhoneScreen = (packet: string | null) => {
    if (packet === lastPacket) return;
    lastPacket = packet;
    const telemetry = packet?.match(/^DIST:(-?\d+),DIR:(CENTER|LEFT|RIGHT)$/);
    if (!telemetry) {
      renderPhoneUI(phoneCanvas, initialPhoneState, phoneCopy);
    } else {
      renderPhoneUI(phoneCanvas, {
        distanceCm: Number(telemetry[1]),
        direction: telemetry[2].toLowerCase() as TiltDirection,
      }, phoneCopy);
    }
    phoneTexture.needsUpdate = true;
  };

  const allTextures = [
    phoneTexture,
    redReflectiveMap,
    redReflectiveBump,
    gripBumpMap,
    printLayerBumpMap,
    batteryWrapMap,
    arduinoSilkMap,
    mpuSilkMap,
    hc05SilkMap,
    sonarMeshMap,
    contactShadowMap,
    ledHaloMap,
  ];

  return {
    phoneCanvas,
    phoneTexture,
    redReflectiveMap,
    redReflectiveBump,
    gripBumpMap,
    printLayerBumpMap,
    batteryWrapMap,
    arduinoSilkMap,
    mpuSilkMap,
    hc05SilkMap,
    sonarMeshMap,
    contactShadowMap,
    ledHaloMap,
    updatePhoneScreen,
    dispose: () => {
      allTextures.forEach((t) => t.dispose());
    },
  };
}
