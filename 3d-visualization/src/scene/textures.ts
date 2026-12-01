import * as THREE from 'three';

export interface PhoneScreenState {
  isObstacleAlert: boolean;
  distanceCm: number;
  directionLabel: string;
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
  updatePhoneScreen: (state: PhoneScreenState) => void;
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

function renderPhoneUI(canvas: HTMLCanvasElement, state: PhoneScreenState) {
  const ctx = canvas.getContext('2d');
  if (!ctx) return;

  const w = canvas.width;
  const h = canvas.height;

  // OLED dark Eyes-Free background
  ctx.fillStyle = '#090d16';
  ctx.fillRect(0, 0, w, h);

  // Subtle top bar
  ctx.fillStyle = '#111827';
  ctx.fillRect(0, 0, w, 64);

  // Status text
  ctx.fillStyle = '#e2e8f0';
  ctx.font = '600 22px "Plus Jakarta Sans", sans-serif';
  ctx.textAlign = 'left';
  ctx.textBaseline = 'middle';
  ctx.fillText('ARGUS', 28, 34);

  ctx.fillStyle = '#94a3b8';
  ctx.font = '500 18px "JetBrains Mono", monospace';
  ctx.textAlign = 'right';
  ctx.fillText('BT 9600', w - 28, 34);

  // Alert / Status card at top
  const bannerY = 84;
  const bannerH = 148;
  drawRoundedRect(ctx, 24, bannerY, w - 48, bannerH, 22);
  if (state.isObstacleAlert) {
    ctx.fillStyle = '#dc2626';
    ctx.fill();
    ctx.strokeStyle = '#fca5a5';
    ctx.lineWidth = 3;
    ctx.stroke();

    ctx.fillStyle = '#fef2f2';
    ctx.font = '700 24px "JetBrains Mono", monospace';
    ctx.textAlign = 'left';
    ctx.fillText(`P1 · ${state.distanceCm} СМ`, 46, bannerY + 42);

    ctx.fillStyle = '#ffffff';
    ctx.font = '700 32px "Plus Jakarta Sans", sans-serif';
    ctx.fillText('Стоп, препятствие', 46, bannerY + 94);

    ctx.fillStyle = '#fee2e2';
    ctx.font = '500 18px "Plus Jakarta Sans", sans-serif';
    ctx.fillText(`Курс: ${state.directionLabel}`, 46, bannerY + 126);
  } else {
    ctx.fillStyle = '#131c2e';
    ctx.fill();
    ctx.strokeStyle = '#24324c';
    ctx.lineWidth = 2;
    ctx.stroke();

    ctx.fillStyle = '#38bdf8';
    ctx.font = '600 20px "JetBrains Mono", monospace';
    ctx.textAlign = 'left';
    ctx.fillText(state.distanceCm < 0 ? 'СОНАР · НЕТ ЭХА' : `СОНАР · ${state.distanceCm} СМ`, 46, bannerY + 44);

    ctx.fillStyle = '#f8fafc';
    ctx.font = '600 28px "Plus Jakarta Sans", sans-serif';
    ctx.fillText('Путь свободен', 46, bannerY + 92);

    ctx.fillStyle = '#94a3b8';
    ctx.font = '500 18px "Plus Jakarta Sans", sans-serif';
    ctx.fillText(`Направление: ${state.directionLabel}`, 46, bannerY + 124);
  }

  // Large Button 1: "Маршрут голосом"
  const btn1Y = 260;
  const btnH = 278;
  drawRoundedRect(ctx, 24, btn1Y, w - 48, btnH, 28);
  ctx.fillStyle = '#1d4ed8';
  ctx.fill();
  ctx.strokeStyle = '#60a5fa';
  ctx.lineWidth = 2;
  ctx.stroke();

  // Microphone icon circle
  ctx.beginPath();
  ctx.arc(w / 2, btn1Y + 96, 40, 0, Math.PI * 2);
  ctx.fillStyle = 'rgba(255,255,255,0.16)';
  ctx.fill();
  ctx.strokeStyle = '#ffffff';
  ctx.lineWidth = 4;
  drawRoundedRect(ctx, w / 2 - 11, btn1Y + 72, 22, 34, 11);
  ctx.stroke();
  ctx.beginPath();
  ctx.arc(w / 2, btn1Y + 98, 19, 0.1 * Math.PI, 0.9 * Math.PI);
  ctx.stroke();
  ctx.beginPath();
  ctx.moveTo(w / 2, btn1Y + 117);
  ctx.lineTo(w / 2, btn1Y + 128);
  ctx.stroke();

  ctx.fillStyle = '#ffffff';
  ctx.font = '700 36px "Plus Jakarta Sans", sans-serif';
  ctx.textAlign = 'center';
  ctx.fillText('Маршрут', w / 2, btn1Y + 186);
  ctx.fillText('голосом', w / 2, btn1Y + 230);

  // Large Button 2: "Что передо мной?"
  const btn2Y = 564;
  drawRoundedRect(ctx, 24, btn2Y, w - 48, btnH, 28);
  ctx.fillStyle = '#182234';
  ctx.fill();
  ctx.strokeStyle = '#334155';
  ctx.lineWidth = 2.5;
  ctx.stroke();

  // Eye / Camera icon
  ctx.beginPath();
  ctx.arc(w / 2, btn2Y + 96, 40, 0, Math.PI * 2);
  ctx.fillStyle = 'rgba(56,189,248,0.14)';
  ctx.fill();
  ctx.strokeStyle = '#38bdf8';
  ctx.lineWidth = 4;
  ctx.beginPath();
  ctx.ellipse(w / 2, btn2Y + 96, 26, 16, 0, 0, Math.PI * 2);
  ctx.stroke();
  ctx.beginPath();
  ctx.arc(w / 2, btn2Y + 96, 8, 0, Math.PI * 2);
  ctx.fillStyle = '#38bdf8';
  ctx.fill();

  ctx.fillStyle = '#f8fafc';
  ctx.font = '700 35px "Plus Jakarta Sans", sans-serif';
  ctx.textAlign = 'center';
  ctx.fillText('Что передо', w / 2, btn2Y + 186);
  ctx.fillText('мной?', w / 2, btn2Y + 230);

  // Bottom home indicator bar
  drawRoundedRect(ctx, w / 2 - 70, h - 28, 140, 7, 4);
  ctx.fillStyle = '#475569';
  ctx.fill();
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

export function createProceduralTextures(maxAnisotropy: number): ProceduralTextureSet {
  const phoneCanvas = document.createElement('canvas');
  phoneCanvas.width = 512;
  phoneCanvas.height = 900;

  const initialPhoneState: PhoneScreenState = {
    isObstacleAlert: false,
    distanceCm: 105,
    directionLabel: 'Прямо',
  };
  renderPhoneUI(phoneCanvas, initialPhoneState);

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

  let lastKey = '';
  const updatePhoneScreen = (state: PhoneScreenState) => {
    const key = `${state.isObstacleAlert}-${state.distanceCm}-${state.directionLabel}`;
    if (key === lastKey) return;
    lastKey = key;
    renderPhoneUI(phoneCanvas, state);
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
