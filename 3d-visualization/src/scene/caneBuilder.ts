import * as THREE from 'three';
import type { ComponentId } from '../data/components';
import type { ProceduralTextureSet } from './textures';

export interface ExplodablePart {
  object: THREE.Object3D;
  basePos: THREE.Vector3;
  explodeOffset: THREE.Vector3;
}

export interface SonarWaveRing {
  mesh: THREE.Mesh;
  material: THREE.MeshBasicMaterial;
  phaseOffset: number;
}

export interface CaneRig {
  root: THREE.Group;
  tiltPivot: THREE.Group;
  explodableParts: ExplodablePart[];
  shellMaterials: THREE.MeshStandardMaterial[];
  coverMaterial: THREE.MeshStandardMaterial;
  shaftMaterial: THREE.MeshStandardMaterial;
  handleMaterial: THREE.MeshStandardMaterial;
  sonarShellMaterial: THREE.MeshStandardMaterial;
  wireGroup: THREE.Group;
  vibroGroup: THREE.Group;
  vibroBaseLocalPos: THREE.Vector3;
  earbudsGroup: THREE.Group;
  earbudsBaseLocalPos: THREE.Vector3;
  leftLedMat: THREE.MeshStandardMaterial;
  rightLedMat: THREE.MeshStandardMaterial;
  leftHalo: THREE.Sprite;
  rightHalo: THREE.Sprite;
  sonarWaves: SonarWaveRing[];
  interactables: THREE.Object3D[];
  componentGroups: Record<ComponentId, THREE.Group>;
  highlightMaterials: Record<ComponentId, THREE.MeshStandardMaterial[]>;
  dispose: () => void;
}

function createRoundedRectShape(width: number, height: number, radius: number): THREE.Shape {
  const shape = new THREE.Shape();
  const x = -width / 2;
  const y = -height / 2;
  const r = Math.min(radius, width / 2, height / 2);
  shape.moveTo(x + r, y);
  shape.lineTo(x + width - r, y);
  shape.quadraticCurveTo(x + width, y, x + width, y + r);
  shape.lineTo(x + width, y + height - r);
  shape.quadraticCurveTo(x + width, y + height, x + width - r, y + height);
  shape.lineTo(x + r, y + height);
  shape.quadraticCurveTo(x, y + height, x, y + height - r);
  shape.lineTo(x, y + r);
  shape.quadraticCurveTo(x, y, x + r, y);
  return shape;
}

function tagClickable(root: THREE.Object3D, id: ComponentId, bucket: THREE.Object3D[]) {
  root.traverse((obj) => {
    if ((obj as THREE.Mesh).isMesh) {
      obj.userData.componentId = id;
      bucket.push(obj);
    }
  });
}

function createAxialResistor(
  geometries: THREE.BufferGeometry[],
  materials: THREE.Material[],
  bandColors: [number, number, number],
  metalMat: THREE.MeshStandardMaterial,
): THREE.Group {
  const g = new THREE.Group();
  const bodyGeo = new THREE.CylinderGeometry(0.0014, 0.0014, 0.0075, 10);
  bodyGeo.rotateZ(Math.PI / 2);
  geometries.push(bodyGeo);
  const bodyMat = new THREE.MeshStandardMaterial({ color: 0xd9c29c, roughness: 0.65, metalness: 0.05 });
  materials.push(bodyMat);
  g.add(new THREE.Mesh(bodyGeo, bodyMat));

  const leadGeo = new THREE.CylinderGeometry(0.00035, 0.00035, 0.015, 6);
  leadGeo.rotateZ(Math.PI / 2);
  geometries.push(leadGeo);
  g.add(new THREE.Mesh(leadGeo, metalMat));

  const bandGeo = new THREE.CylinderGeometry(0.00148, 0.00148, 0.0009, 10);
  bandGeo.rotateZ(Math.PI / 2);
  geometries.push(bandGeo);

  bandColors.forEach((hex, idx) => {
    const bMat = new THREE.MeshStandardMaterial({ color: hex, roughness: 0.5 });
    materials.push(bMat);
    const band = new THREE.Mesh(bandGeo, bMat);
    band.position.x = -0.002 + idx * 0.0018;
    g.add(band);
  });

  return g;
}

export function buildArgusCane(textures: ProceduralTextureSet): CaneRig {
  const geometries: THREE.BufferGeometry[] = [];
  const materials: THREE.Material[] = [];

  const trackGeo = <T extends THREE.BufferGeometry>(g: T): T => {
    geometries.push(g);
    return g;
  };
  const trackMat = <T extends THREE.Material>(m: T): T => {
    materials.push(m);
    return m;
  };

  const root = new THREE.Group();
  const tiltPivot = new THREE.Group();
  root.add(tiltPivot);

  const explodableParts: ExplodablePart[] = [];
  const registerExplode = (object: THREE.Object3D, offset: [number, number, number]) => {
    explodableParts.push({
      object,
      basePos: object.position.clone(),
      explodeOffset: new THREE.Vector3(offset[0], offset[1], offset[2]),
    });
  };

  const interactables: THREE.Object3D[] = [];
  const componentGroups = {} as Record<ComponentId, THREE.Group>;
  const highlightMaterials: Record<ComponentId, THREE.MeshStandardMaterial[]> = {
    'arduino-nano': [],
    'battery-shield': [],
    'mpu6050': [],
    'hc05-bt': [],
    'vibro-driver': [],
    'turn-leds': [],
    'sonar-module': [],
    'phone-clip': [],
  };

  // Shared PBR materials
  const shaftMaterial = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0xe8edf3,
      roughness: 0.34,
      metalness: 0.24,
      transparent: true,
      opacity: 1,
    }),
  );

  const anodizedAluminumMat = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0x94a3b8,
      roughness: 0.28,
      metalness: 0.82,
    }),
  );

  const chromeMat = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0xe2e8f0,
      roughness: 0.16,
      metalness: 0.92,
    }),
  );

  const goldPinMat = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0xf0c24b,
      roughness: 0.22,
      metalness: 0.9,
    }),
  );

  const darkIcMat = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0x181c24,
      roughness: 0.45,
      metalness: 0.15,
    }),
  );

  const handleMaterial = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0x22262e,
      roughness: 0.82,
      metalness: 0.08,
      bumpMap: textures.gripBumpMap,
      bumpScale: 0.0018,
      transparent: true,
      opacity: 1,
    }),
  );

  const matteDarkClipMat = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0x272d38,
      roughness: 0.72,
      metalness: 0.1,
      bumpMap: textures.printLayerBumpMap,
      bumpScale: 0.0007,
    }),
  );

  const enclosureMat = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0xd5dee9,
      roughness: 0.54,
      metalness: 0.12,
      bumpMap: textures.printLayerBumpMap,
      bumpScale: 0.0009,
      transparent: true,
      opacity: 1,
    }),
  );

  const coverMaterial = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0xc7d2e0,
      roughness: 0.44,
      metalness: 0.12,
      bumpMap: textures.printLayerBumpMap,
      bumpScale: 0.0007,
      transparent: true,
      opacity: 0.96,
    }),
  );

  const sonarShellMaterial = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0x2b313c,
      roughness: 0.65,
      metalness: 0.12,
      bumpMap: textures.printLayerBumpMap,
      bumpScale: 0.0006,
      transparent: true,
      opacity: 1,
    }),
  );

  const rubberTipMat = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0x1f242c,
      roughness: 0.88,
      metalness: 0.05,
    }),
  );

  const redBandMat = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0xffffff,
      map: textures.redReflectiveMap,
      bumpMap: textures.redReflectiveBump,
      bumpScale: 0.001,
      roughness: 0.34,
      metalness: 0.18,
      transparent: true,
      opacity: 1,
    }),
  );

  // =========================================================================
  // 1. PRIMARY CANE SHAFT, RED REFLECTIVE BAND & ROUNDED FERRULE (Height 1.35m)
  // =========================================================================
  const shaftGroup = new THREE.Group();
  tiltPivot.add(shaftGroup);

  // Rounded rubberized bottom tip (LatheGeometry grounded flush at y = 0)
  const tipPoints = [
    new THREE.Vector2(0.0, 0.0),
    new THREE.Vector2(0.0085, 0.0015),
    new THREE.Vector2(0.0145, 0.007),
    new THREE.Vector2(0.0155, 0.016),
    new THREE.Vector2(0.014, 0.029),
    new THREE.Vector2(0.0124, 0.044),
    new THREE.Vector2(0.0112, 0.046),
  ];
  const tipGeo = trackGeo(new THREE.LatheGeometry(tipPoints, 22));
  const tipMesh = new THREE.Mesh(tipGeo, rubberTipMat);
  shaftGroup.add(tipMesh);

  // Anodized collar ring above tip
  const tipCollarGeo = trackGeo(new THREE.CylinderGeometry(0.0122, 0.0125, 0.012, 20));
  const tipCollar = new THREE.Mesh(tipCollarGeo, anodizedAluminumMat);
  tipCollar.position.y = 0.052;
  shaftGroup.add(tipCollar);

  // Main thin white tubular shaft (y = 0.058 to 1.145)
  const shaftGeo = trackGeo(new THREE.CylinderGeometry(0.0108, 0.0108, 1.09, 20, 1, false));
  const shaftMesh = new THREE.Mesh(shaftGeo, shaftMaterial);
  shaftMesh.position.y = 0.602;
  shaftMesh.renderOrder = 2;
  shaftGroup.add(shaftMesh);

  // Red reflective safety band in lower third (y = 0.24 to 0.44)
  const redBandGeo = trackGeo(new THREE.CylinderGeometry(0.01125, 0.01125, 0.20, 20, 1, true));
  const redBandMesh = new THREE.Mesh(redBandGeo, redBandMat);
  redBandMesh.position.y = 0.34;
  redBandMesh.renderOrder = 3;
  shaftGroup.add(redBandMesh);

  // Subtle modular folding joint rings along shaft
  const jointGeo = trackGeo(new THREE.CylinderGeometry(0.0118, 0.0118, 0.014, 20));
  [0.48, 0.77].forEach((yPos) => {
    const joint = new THREE.Mesh(jointGeo, anodizedAluminumMat);
    joint.position.y = yPos;
    shaftGroup.add(joint);
  });

  // =========================================================================
  // 2. FOUR INTERNAL INSULATED WIRES INSIDE HOLLOW TUBE (Sonar -> Electronics Box)
  // =========================================================================
  const wireGroup = new THREE.Group();
  tiltPivot.add(wireGroup);

  const wireDefs: Array<{ color: number; xOff: number; zOff: number; endX: number }> = [
    { color: 0xef4444, xOff: -0.0032, zOff: 0.0022, endX: -0.009 }, // Red (5V)
    { color: 0x1e293b, xOff: -0.0011, zOff: -0.0024, endX: -0.003 }, // Black (GND)
    { color: 0x22c55e, xOff: 0.0011, zOff: 0.0022, endX: 0.003 }, // Green (TRIG D5)
    { color: 0x38bdf8, xOff: 0.0032, zOff: -0.0022, endX: 0.009 }, // Light Blue (ECHO D6)
  ];

  wireDefs.forEach((w) => {
    const curve = new THREE.CatmullRomCurve3([
      new THREE.Vector3(w.xOff, 0.34, 0.022),
      new THREE.Vector3(w.xOff, 0.355, 0.005),
      new THREE.Vector3(w.xOff, 0.48, w.zOff),
      new THREE.Vector3(w.xOff * 0.9, 0.72, w.zOff),
      new THREE.Vector3(w.xOff, 0.88, -0.004),
      new THREE.Vector3(w.endX, 0.935, -0.036),
    ]);
    const tubeGeo = trackGeo(new THREE.TubeGeometry(curve, 22, 0.00095, 6, false));
    const tubeMat = trackMat(
      new THREE.MeshStandardMaterial({
        color: w.color,
        roughness: 0.48,
        metalness: 0.06,
      }),
    );
    const wireMesh = new THREE.Mesh(tubeGeo, tubeMat);
    wireMesh.renderOrder = 1;
    wireGroup.add(wireMesh);
  });

  // =========================================================================
  // 3. ERGONOMIC UPPER HANDLE (y = 1.135..1.35) + NODE #5 VIBRO + NODE #6 LEDs
  // =========================================================================
  const handleOuterGroup = new THREE.Group();
  handleOuterGroup.position.set(0, 1.135, 0);
  tiltPivot.add(handleOuterGroup);

  // Lower anodized transition collar
  const handleCollarGeo = trackGeo(new THREE.CylinderGeometry(0.0155, 0.0122, 0.018, 22));
  const handleCollar = new THREE.Mesh(handleCollarGeo, anodizedAluminumMat);
  handleCollar.position.y = 0.009;
  handleOuterGroup.add(handleCollar);

  // Sculpted ergonomic grip body (LatheGeometry with palm swell & tapered neck)
  const gripPoints = [
    new THREE.Vector2(0.0152, 0.018),
    new THREE.Vector2(0.0168, 0.032),
    new THREE.Vector2(0.0182, 0.075),
    new THREE.Vector2(0.0192, 0.125),
    new THREE.Vector2(0.0186, 0.175),
    new THREE.Vector2(0.0172, 0.200),
    new THREE.Vector2(0.0130, 0.212),
    new THREE.Vector2(0.0001, 0.216),
  ];
  const gripGeo = trackGeo(new THREE.LatheGeometry(gripPoints, 24));
  const gripMesh = new THREE.Mesh(gripGeo, handleMaterial);
  gripMesh.renderOrder = 2;
  handleOuterGroup.add(gripMesh);

  // Subtle ergonomic tactile rings around handle
  const ringGeo = trackGeo(new THREE.TorusGeometry(0.0188, 0.0009, 8, 24));
  ringGeo.rotateX(Math.PI / 2);
  [0.065, 0.088, 0.111, 0.134, 0.157].forEach((ry) => {
    const rMesh = new THREE.Mesh(ringGeo, matteDarkClipMat);
    rMesh.position.y = ry;
    handleOuterGroup.add(rMesh);
  });

  // Top metallic accent bezel & wrist lanyard eyelet
  const capRingGeo = trackGeo(new THREE.TorusGeometry(0.014, 0.0012, 8, 22));
  capRingGeo.rotateX(Math.PI / 2);
  const capRing = new THREE.Mesh(capRingGeo, anodizedAluminumMat);
  capRing.position.y = 0.206;
  handleOuterGroup.add(capRing);

  const strapLoopGeo = trackGeo(new THREE.TorusGeometry(0.006, 0.0012, 8, 16));
  const strapLoop = new THREE.Mesh(strapLoopGeo, chromeMat);
  strapLoop.position.set(0, 0.214, -0.013);
  strapLoop.rotation.y = Math.PI / 2;
  handleOuterGroup.add(strapLoop);

  registerExplode(handleOuterGroup, [0, 0.06, 0]);

  // --- NODE #6: 2 Turn-Signal LEDs (D2 Left Green, D3 Right Amber) + 470 Ohm Resistors ---
  const turnLedsGroup = new THREE.Group();
  turnLedsGroup.position.set(0, 1.305, 0);
  tiltPivot.add(turnLedsGroup);
  componentGroups['turn-leds'] = turnLedsGroup;

  const leftLedMat = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0x16a34a,
      emissive: 0x22c55e,
      emissiveIntensity: 0.22,
      roughness: 0.18,
      metalness: 0.05,
    }),
  );
  const rightLedMat = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0xd97706,
      emissive: 0xf59e0b,
      emissiveIntensity: 0.22,
      roughness: 0.18,
      metalness: 0.05,
    }),
  );
  highlightMaterials['turn-leds'].push(leftLedMat, rightLedMat);

  const ledBezelGeo = trackGeo(new THREE.CylinderGeometry(0.0056, 0.0064, 0.0045, 16));
  ledBezelGeo.rotateX(Math.PI / 2);
  const ledDomeGeo = trackGeo(new THREE.SphereGeometry(0.0046, 14, 10, 0, Math.PI * 2, 0, Math.PI * 0.65));
  ledDomeGeo.rotateX(Math.PI / 2);

  // Left LED assembly (-X, +Z shoulder)
  const leftLedUnit = new THREE.Group();
  leftLedUnit.position.set(-0.0145, 0.0, 0.0135);
  leftLedUnit.rotation.y = -0.58;
  leftLedUnit.add(new THREE.Mesh(ledBezelGeo, chromeMat));
  const leftDome = new THREE.Mesh(ledDomeGeo, leftLedMat);
  leftDome.position.z = 0.0012;
  leftLedUnit.add(leftDome);
  turnLedsGroup.add(leftLedUnit);

  // Right LED assembly (+X, +Z shoulder)
  const rightLedUnit = new THREE.Group();
  rightLedUnit.position.set(0.0145, 0.0, 0.0135);
  rightLedUnit.rotation.y = 0.58;
  rightLedUnit.add(new THREE.Mesh(ledBezelGeo, chromeMat));
  const rightDome = new THREE.Mesh(ledDomeGeo, rightLedMat);
  rightDome.position.z = 0.0012;
  rightLedUnit.add(rightDome);
  turnLedsGroup.add(rightLedUnit);

  // Two 470 Ohm current-limiting resistors (Yellow-Violet-Brown) behind LEDs
  const r470Left = createAxialResistor(geometries, materials, [0xeab308, 0x7c3aed, 0x92400e], chromeMat);
  r470Left.position.set(-0.0085, -0.012, 0.004);
  r470Left.rotation.z = Math.PI / 2;
  turnLedsGroup.add(r470Left);

  const r470Right = createAxialResistor(geometries, materials, [0xeab308, 0x7c3aed, 0x92400e], chromeMat);
  r470Right.position.set(0.0085, -0.012, 0.004);
  r470Right.rotation.z = Math.PI / 2;
  turnLedsGroup.add(r470Right);

  // Additive glow sprites for active turn signals
  const leftHaloMat = trackMat(
    new THREE.SpriteMaterial({
      map: textures.ledHaloMap,
      color: 0x4ade80,
      transparent: true,
      opacity: 0.0,
      depthWrite: false,
      blending: THREE.AdditiveBlending,
    }),
  );
  const leftHalo = new THREE.Sprite(leftHaloMat);
  leftHalo.position.set(-0.017, 0, 0.018);
  leftHalo.scale.set(0.055, 0.055, 1);
  turnLedsGroup.add(leftHalo);

  const rightHaloMat = trackMat(
    new THREE.SpriteMaterial({
      map: textures.ledHaloMap,
      color: 0xfbbf24,
      transparent: true,
      opacity: 0.0,
      depthWrite: false,
      blending: THREE.AdditiveBlending,
    }),
  );
  const rightHalo = new THREE.Sprite(rightHaloMat);
  rightHalo.position.set(0.017, 0, 0.018);
  rightHalo.scale.set(0.055, 0.055, 1);
  turnLedsGroup.add(rightHalo);

  tagClickable(turnLedsGroup, 'turn-leds', interactables);
  registerExplode(turnLedsGroup, [0, 0.11, 0.055]);

  // --- NODE #5: Vibration Motor Driver (2-pin DC motor + SS8050 + 1k + 1N4007) inside handle ---
  const vibroGroup = new THREE.Group();
  vibroGroup.position.set(0, 1.225, 0);
  tiltPivot.add(vibroGroup);
  componentGroups['vibro-driver'] = vibroGroup;

  const motorBodyMat = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0xd4dde8,
      roughness: 0.24,
      metalness: 0.88,
    }),
  );
  highlightMaterials['vibro-driver'].push(motorBodyMat);

  // Cylindrical ERM vibration motor + eccentric copper counterweight
  const motorCanGeo = trackGeo(new THREE.CylinderGeometry(0.0062, 0.0062, 0.022, 16));
  const motorCan = new THREE.Mesh(motorCanGeo, motorBodyMat);
  motorCan.position.y = 0.012;
  vibroGroup.add(motorCan);

  const eccMat = trackMat(new THREE.MeshStandardMaterial({ color: 0xb45309, roughness: 0.3, metalness: 0.85 }));
  const eccGeo = trackGeo(new THREE.CylinderGeometry(0.0056, 0.0056, 0.006, 14, 1, false, 0, Math.PI * 1.25));
  const eccMesh = new THREE.Mesh(eccGeo, eccMat);
  eccMesh.position.set(0.001, 0.0265, 0);
  vibroGroup.add(eccMesh);

  // Compact driver sub-PCB below motor
  const vibroPcbMat = trackMat(new THREE.MeshStandardMaterial({ color: 0x0f766e, roughness: 0.5, metalness: 0.15 }));
  highlightMaterials['vibro-driver'].push(vibroPcbMat);
  const vibroPcbGeo = trackGeo(new THREE.BoxGeometry(0.014, 0.022, 0.002));
  const vibroPcb = new THREE.Mesh(vibroPcbGeo, vibroPcbMat);
  vibroPcb.position.set(0, -0.012, 0);
  vibroGroup.add(vibroPcb);

  // SS8050 TO-92 transistor (flat D-cylinder)
  const to92Geo = trackGeo(new THREE.CylinderGeometry(0.0025, 0.0025, 0.005, 10, 1, false, 0, Math.PI));
  const ss8050 = new THREE.Mesh(to92Geo, darkIcMat);
  ss8050.position.set(-0.0032, -0.009, 0.0028);
  vibroGroup.add(ss8050);

  // 1N4007 flyback diode (black cylinder with silver cathode ring)
  const diodeGeo = trackGeo(new THREE.CylinderGeometry(0.0014, 0.0014, 0.0065, 10));
  const diode = new THREE.Mesh(diodeGeo, darkIcMat);
  diode.position.set(0.0034, -0.011, 0.0026);
  vibroGroup.add(diode);
  const diodeStripeGeo = trackGeo(new THREE.CylinderGeometry(0.00146, 0.00146, 0.0012, 10));
  const diodeStripe = new THREE.Mesh(diodeStripeGeo, chromeMat);
  diodeStripe.position.set(0.0034, -0.009, 0.0026);
  vibroGroup.add(diodeStripe);

  // 1 kOhm base resistor (Brown-Black-Red)
  const r1kVibro = createAxialResistor(geometries, materials, [0x92400e, 0x111827, 0xdc2626], chromeMat);
  r1kVibro.position.set(0, -0.018, 0.0024);
  vibroGroup.add(r1kVibro);

  const vibroBaseLocalPos = vibroGroup.position.clone();
  tagClickable(vibroGroup, 'vibro-driver', interactables);
  registerExplode(vibroGroup, [0.095, 0.055, 0]);

  // =========================================================================
  // 4. COMPACT 3D-PRINTED ELECTRONICS BOX (Upper Third, Rear -Z, y = 0.83..1.05)
  // =========================================================================
  const boxMainGroup = new THREE.Group();
  boxMainGroup.position.set(0, 0.94, -0.044);
  tiltPivot.add(boxMainGroup);

  // Main chassis shell (beveled ExtrudeGeometry)
  const boxShape = createRoundedRectShape(0.058, 0.185, 0.011);
  const boxBaseGeo = trackGeo(
    new THREE.ExtrudeGeometry(boxShape, {
      depth: 0.042,
      bevelEnabled: true,
      bevelThickness: 0.004,
      bevelSize: 0.003,
      bevelSegments: 2,
      curveSegments: 8,
    }),
  );
  boxBaseGeo.center();
  const boxBaseMesh = new THREE.Mesh(boxBaseGeo, enclosureMat);
  boxBaseMesh.renderOrder = 3;
  boxMainGroup.add(boxBaseMesh);

  // Two clean shaft-clamping collars securing box to cane tube
  const clampGeo = trackGeo(new THREE.CylinderGeometry(0.0145, 0.0145, 0.018, 18));
  [-0.068, 0.068].forEach((cy) => {
    const clamp = new THREE.Mesh(clampGeo, matteDarkClipMat);
    clamp.position.set(0, cy, 0.044);
    boxMainGroup.add(clamp);
  });

  // Removable translucent rear cover with visible USB-C port cutout frame
  const boxCoverGroup = new THREE.Group();
  boxCoverGroup.position.set(0, 0.94, -0.070);
  tiltPivot.add(boxCoverGroup);

  const coverShape = createRoundedRectShape(0.056, 0.182, 0.010);
  // USB-C cutout near bottom of rear cover
  const usbHole = new THREE.Path();
  const uw = 0.013;
  const uh = 0.0062;
  const uy = -0.072;
  usbHole.moveTo(-uw / 2 + 0.002, uy - uh / 2);
  usbHole.lineTo(uw / 2 - 0.002, uy - uh / 2);
  usbHole.quadraticCurveTo(uw / 2, uy - uh / 2, uw / 2, uy);
  usbHole.quadraticCurveTo(uw / 2, uy + uh / 2, uw / 2 - 0.002, uy + uh / 2);
  usbHole.lineTo(-uw / 2 + 0.002, uy + uh / 2);
  usbHole.quadraticCurveTo(-uw / 2, uy + uh / 2, -uw / 2, uy);
  usbHole.quadraticCurveTo(-uw / 2, uy - uh / 2, -uw / 2 + 0.002, uy - uh / 2);
  coverShape.holes.push(usbHole);

  const coverGeo = trackGeo(
    new THREE.ExtrudeGeometry(coverShape, {
      depth: 0.005,
      bevelEnabled: true,
      bevelThickness: 0.002,
      bevelSize: 0.002,
      bevelSegments: 2,
      curveSegments: 8,
    }),
  );
  coverGeo.center();
  const coverMesh = new THREE.Mesh(coverGeo, coverMaterial);
  coverMesh.renderOrder = 4;
  boxCoverGroup.add(coverMesh);

  // Recessed dark bezel framing the open USB-C cutout without blocking the port
  const usbTopBotGeo = trackGeo(new THREE.BoxGeometry(0.0155, 0.0014, 0.0055));
  const usbSideGeo = trackGeo(new THREE.BoxGeometry(0.0016, 0.0072, 0.0055));
  const usbTop = new THREE.Mesh(usbTopBotGeo, darkIcMat);
  usbTop.position.set(0, -0.0686, -0.001);
  const usbBot = new THREE.Mesh(usbTopBotGeo, darkIcMat);
  usbBot.position.set(0, -0.0754, -0.001);
  const usbLeft = new THREE.Mesh(usbSideGeo, darkIcMat);
  usbLeft.position.set(-0.0072, -0.072, -0.001);
  const usbRight = new THREE.Mesh(usbSideGeo, darkIcMat);
  usbRight.position.set(0.0072, -0.072, -0.001);
  boxCoverGroup.add(usbTop, usbBot, usbLeft, usbRight);

  registerExplode(boxCoverGroup, [0, 0, -0.155]);

  // --- NODE #1: Arduino Nano Type-C (Top center inside box) ---
  const arduinoGroup = new THREE.Group();
  arduinoGroup.position.set(-0.011, 0.992, -0.048);
  tiltPivot.add(arduinoGroup);
  componentGroups['arduino-nano'] = arduinoGroup;

  const arduinoPcbMat = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0xffffff,
      map: textures.arduinoSilkMap,
      roughness: 0.42,
      metalness: 0.14,
    }),
  );
  highlightMaterials['arduino-nano'].push(arduinoPcbMat);

  const arduinoPcbGeo = trackGeo(new THREE.BoxGeometry(0.0185, 0.045, 0.0022));
  arduinoGroup.add(new THREE.Mesh(arduinoPcbGeo, arduinoPcbMat));

  // ATmega328P QFP-32 rotated 45 deg
  const mcuGeo = trackGeo(new THREE.BoxGeometry(0.0072, 0.0072, 0.0016));
  const mcu = new THREE.Mesh(mcuGeo, darkIcMat);
  mcu.position.set(0, 0.003, -0.0018);
  mcu.rotation.z = Math.PI / 4;
  arduinoGroup.add(mcu);

  // USB-C silver metal shell at top edge
  const usbcGeo = trackGeo(new THREE.BoxGeometry(0.0092, 0.0075, 0.0034));
  const usbc = new THREE.Mesh(usbcGeo, chromeMat);
  usbc.position.set(0, 0.020, -0.0024);
  arduinoGroup.add(usbc);

  // Tactile reset button
  const resetGeo = trackGeo(new THREE.CylinderGeometry(0.0016, 0.0016, 0.0016, 10));
  resetGeo.rotateX(Math.PI / 2);
  const resetBtn = new THREE.Mesh(resetGeo, anodizedAluminumMat);
  resetBtn.position.set(0, -0.009, -0.0019);
  arduinoGroup.add(resetBtn);

  // 30 gold header pins
  const pinGeo = trackGeo(new THREE.BoxGeometry(0.00075, 0.00075, 0.0055));
  const nanoPins = new THREE.InstancedMesh(pinGeo, goldPinMat, 30);
  const pinDummy = new THREE.Object3D();
  for (let i = 0; i < 15; i++) {
    const py = -0.0175 + i * 0.0025;
    pinDummy.position.set(-0.0076, py, 0.0025);
    pinDummy.updateMatrix();
    nanoPins.setMatrixAt(i, pinDummy.matrix);

    pinDummy.position.set(0.0076, py, 0.0025);
    pinDummy.updateMatrix();
    nanoPins.setMatrixAt(i + 15, pinDummy.matrix);
  }
  nanoPins.instanceMatrix.needsUpdate = true;
  nanoPins.computeBoundingSphere();
  arduinoGroup.add(nanoPins);

  tagClickable(arduinoGroup, 'arduino-nano', interactables);
  registerExplode(arduinoGroup, [-0.055, 0.048, -0.088]);

  // --- NODE #2: 18650 Battery Shield V3 + 18650 Cell (Right/Center inside box) ---
  const batteryGroup = new THREE.Group();
  batteryGroup.position.set(0.013, 0.938, -0.044);
  tiltPivot.add(batteryGroup);
  componentGroups['battery-shield'] = batteryGroup;

  const shieldPcbMat = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0x1e293b,
      roughness: 0.48,
      metalness: 0.16,
    }),
  );
  const batteryCellMat = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0xffffff,
      map: textures.batteryWrapMap,
      roughness: 0.28,
      metalness: 0.35,
    }),
  );
  highlightMaterials['battery-shield'].push(shieldPcbMat, batteryCellMat);

  // Shield V3 backing PCB
  const shieldPcbGeo = trackGeo(new THREE.BoxGeometry(0.026, 0.092, 0.0022));
  const shieldPcb = new THREE.Mesh(shieldPcbGeo, shieldPcbMat);
  shieldPcb.position.set(0, 0, 0.010);
  batteryGroup.add(shieldPcb);

  // Battery holder cradle clips (top and bottom)
  const cradleCapGeo = trackGeo(new THREE.BoxGeometry(0.022, 0.006, 0.020));
  const cradleTop = new THREE.Mesh(cradleCapGeo, darkIcMat);
  cradleTop.position.set(0, 0.036, 0);
  const cradleBot = new THREE.Mesh(cradleCapGeo, darkIcMat);
  cradleBot.position.set(0, -0.036, 0);
  batteryGroup.add(cradleTop, cradleBot);

  // Cylindrical 18650 Li-Ion Cell (diameter 18mm, length 65mm)
  const cellGeo = trackGeo(new THREE.CylinderGeometry(0.009, 0.009, 0.065, 20));
  const cellMesh = new THREE.Mesh(cellGeo, batteryCellMat);
  batteryGroup.add(cellMesh);

  // Metallic positive cap & negative base on cell
  const cellTermGeo = trackGeo(new THREE.CylinderGeometry(0.0055, 0.0065, 0.0025, 16));
  const posTerm = new THREE.Mesh(cellTermGeo, chromeMat);
  posTerm.position.y = 0.0335;
  batteryGroup.add(posTerm);

  // Shield USB-C charging port at bottom edge aligned with enclosure cutout
  const chargePortGeo = trackGeo(new THREE.BoxGeometry(0.010, 0.006, 0.0045));
  const chargePort = new THREE.Mesh(chargePortGeo, chromeMat);
  chargePort.position.set(-0.013, -0.070, -0.014);
  batteryGroup.add(chargePort);

  // 5V boost inductor cube
  const inductorGeo = trackGeo(new THREE.BoxGeometry(0.0065, 0.0065, 0.004));
  const inductor = new THREE.Mesh(inductorGeo, darkIcMat);
  inductor.position.set(0, -0.043, 0.006);
  batteryGroup.add(inductor);

  tagClickable(batteryGroup, 'battery-shield', interactables);
  registerExplode(batteryGroup, [0.088, 0.0, -0.052]);

  // --- NODE #3: MPU6050 (GY-521) (Lower-left inside box) ---
  const mpuGroup = new THREE.Group();
  mpuGroup.position.set(-0.013, 0.928, -0.050);
  tiltPivot.add(mpuGroup);
  componentGroups['mpu6050'] = mpuGroup;

  const mpuPcbMat = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0xffffff,
      map: textures.mpuSilkMap,
      roughness: 0.42,
      metalness: 0.14,
    }),
  );
  highlightMaterials['mpu6050'].push(mpuPcbMat);

  const mpuPcbGeo = trackGeo(new THREE.BoxGeometry(0.016, 0.021, 0.002));
  mpuGroup.add(new THREE.Mesh(mpuPcbGeo, mpuPcbMat));

  // Central QFN-24 MEMS chip
  const memsGeo = trackGeo(new THREE.BoxGeometry(0.0045, 0.0045, 0.0012));
  const memsChip = new THREE.Mesh(memsGeo, darkIcMat);
  memsChip.position.set(0, 0.001, -0.0015);
  mpuGroup.add(memsChip);

  // 8-pin header via InstancedMesh
  const mpuPins = new THREE.InstancedMesh(pinGeo, goldPinMat, 8);
  for (let i = 0; i < 8; i++) {
    pinDummy.position.set(-0.0065 + i * 0.00185, -0.0085, 0.002);
    pinDummy.updateMatrix();
    mpuPins.setMatrixAt(i, pinDummy.matrix);
  }
  mpuPins.instanceMatrix.needsUpdate = true;
  mpuPins.computeBoundingSphere();
  mpuGroup.add(mpuPins);

  tagClickable(mpuGroup, 'mpu6050', interactables);
  registerExplode(mpuGroup, [-0.105, -0.012, -0.068]);

  // --- NODE #4: HC-05 Bluetooth + 1k/2k Voltage Divider (Bottom-left inside box) ---
  const hc05Group = new THREE.Group();
  hc05Group.position.set(-0.011, 0.884, -0.049);
  tiltPivot.add(hc05Group);
  componentGroups['hc05-bt'] = hc05Group;

  const hc05PcbMat = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0xffffff,
      map: textures.hc05SilkMap,
      roughness: 0.44,
      metalness: 0.15,
    }),
  );
  highlightMaterials['hc05-bt'].push(hc05PcbMat);

  const hc05PcbGeo = trackGeo(new THREE.BoxGeometry(0.017, 0.036, 0.0022));
  hc05Group.add(new THREE.Mesh(hc05PcbGeo, hc05PcbMat));

  // Bluetooth RF IC chip
  const rfChipGeo = trackGeo(new THREE.BoxGeometry(0.0075, 0.009, 0.0018));
  const rfChip = new THREE.Mesh(rfChipGeo, darkIcMat);
  rfChip.position.set(0, -0.002, -0.0018);
  hc05Group.add(rfChip);

  // 1 kOhm (Brown-Black-Red) & 2 kOhm (Red-Black-Red) RXD Voltage Divider resistors
  const r1kBt = createAxialResistor(geometries, materials, [0x92400e, 0x111827, 0xdc2626], chromeMat);
  r1kBt.position.set(-0.001, -0.013, -0.003);
  hc05Group.add(r1kBt);

  const r2kBt = createAxialResistor(geometries, materials, [0xdc2626, 0x111827, 0xdc2626], chromeMat);
  r2kBt.position.set(-0.001, -0.0175, -0.003);
  hc05Group.add(r2kBt);

  tagClickable(hc05Group, 'hc05-bt', interactables);
  registerExplode(hc05Group, [-0.072, -0.068, -0.095]);

  // =========================================================================
  // 5. NODE #8: 3D SMARTPHONE CLIP + SMARTPHONE (EYES-FREE UI) + WIRELESS EARBUDS
  // =========================================================================
  const phoneAssemblyGroup = new THREE.Group();
  phoneAssemblyGroup.position.set(0, 1.035, 0.056);
  tiltPivot.add(phoneAssemblyGroup);
  componentGroups['phone-clip'] = phoneAssemblyGroup;

  // 3D-printed shaft clamp & angled bracket
  const phoneClampRingGeo = trackGeo(new THREE.CylinderGeometry(0.015, 0.015, 0.032, 20));
  const phoneClampRing = new THREE.Mesh(phoneClampRingGeo, matteDarkClipMat);
  phoneClampRing.position.set(0, -0.012, -0.056);
  phoneAssemblyGroup.add(phoneClampRing);

  const armGeo = trackGeo(new THREE.BoxGeometry(0.016, 0.018, 0.052));
  const arm = new THREE.Mesh(armGeo, matteDarkClipMat);
  arm.position.set(0, -0.010, -0.028);
  phoneAssemblyGroup.add(arm);

  // Cradle jaws gripping smartphone edges
  const cradleBackGeo = trackGeo(new THREE.BoxGeometry(0.084, 0.036, 0.007));
  const cradleBack = new THREE.Mesh(cradleBackGeo, matteDarkClipMat);
  cradleBack.position.set(0, -0.004, -0.006);
  cradleBack.rotation.x = -0.32;
  phoneAssemblyGroup.add(cradleBack);

  const jawGeo = trackGeo(new THREE.BoxGeometry(0.006, 0.036, 0.018));
  [-0.041, 0.041].forEach((jx) => {
    const jaw = new THREE.Mesh(jawGeo, matteDarkClipMat);
    jaw.position.set(jx, -0.004, 0.001);
    jaw.rotation.x = -0.32;
    phoneAssemblyGroup.add(jaw);
  });

  // Modern Android Smartphone tilted ~18 deg up for comfortable sight & forward camera
  const phoneTiltGroup = new THREE.Group();
  phoneTiltGroup.rotation.x = -0.32;
  phoneTiltGroup.position.set(0, 0.010, 0.004);
  phoneAssemblyGroup.add(phoneTiltGroup);

  const phoneBodyShape = createRoundedRectShape(0.075, 0.154, 0.009);
  const phoneBodyGeo = trackGeo(
    new THREE.ExtrudeGeometry(phoneBodyShape, {
      depth: 0.0075,
      bevelEnabled: true,
      bevelThickness: 0.0012,
      bevelSize: 0.001,
      bevelSegments: 2,
      curveSegments: 8,
    }),
  );
  phoneBodyGeo.center();
  const phoneFrameMat = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0x1e2430,
      roughness: 0.25,
      metalness: 0.72,
    }),
  );
  highlightMaterials['phone-clip'].push(phoneFrameMat);
  phoneTiltGroup.add(new THREE.Mesh(phoneBodyGeo, phoneFrameMat));

  // Crisp OLED screen displaying Eyes-Free Argus UI (+Z front face)
  const screenGeo = trackGeo(new THREE.PlaneGeometry(0.068, 0.142));
  const screenMat = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0xffffff,
      map: textures.phoneTexture,
      emissiveMap: textures.phoneTexture,
      emissive: 0xffffff,
      emissiveIntensity: 0.52,
      roughness: 0.12,
      metalness: 0.05,
    }),
  );
  const screenMesh = new THREE.Mesh(screenGeo, screenMat);
  screenMesh.position.z = 0.0051;
  phoneTiltGroup.add(screenMesh);

  // Rear dual-camera island on back of phone (-Z face)
  const camIslandGeo = trackGeo(new THREE.BoxGeometry(0.022, 0.044, 0.003));
  const camIsland = new THREE.Mesh(camIslandGeo, darkIcMat);
  camIsland.position.set(-0.018, 0.044, -0.0052);
  phoneTiltGroup.add(camIsland);

  const lensGeo = trackGeo(new THREE.CylinderGeometry(0.0062, 0.0062, 0.0025, 16));
  lensGeo.rotateX(Math.PI / 2);
  [0.054, 0.036].forEach((ly) => {
    const lensRing = new THREE.Mesh(lensGeo, chromeMat);
    lensRing.position.set(-0.018, ly, -0.0068);
    phoneTiltGroup.add(lensRing);
  });

  // Floating Wireless Earbuds nearby + Dashed Bluetooth Audio Line
  const earbudsGroup = new THREE.Group();
  earbudsGroup.position.set(0.118, 0.072, 0.022);
  phoneAssemblyGroup.add(earbudsGroup);

  const earbudWhiteMat = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0xe2e8f0,
      roughness: 0.24,
      metalness: 0.18,
    }),
  );
  highlightMaterials['phone-clip'].push(earbudWhiteMat);

  const budHeadGeo = trackGeo(new THREE.SphereGeometry(0.009, 14, 12));
  const budStemGeo = trackGeo(new THREE.CylinderGeometry(0.0028, 0.0022, 0.024, 12));
  const budTipGeo = trackGeo(new THREE.SphereGeometry(0.0062, 12, 10));

  [-1, 1].forEach((side) => {
    const bud = new THREE.Group();
    bud.position.set(side * 0.018, side === -1 ? 0.005 : -0.006, side * 0.006);
    bud.rotation.set(0.18, side * 0.45, side * 0.14);

    const head = new THREE.Mesh(budHeadGeo, earbudWhiteMat);
    head.scale.set(1.0, 0.9, 1.15);
    bud.add(head);

    const stem = new THREE.Mesh(budStemGeo, earbudWhiteMat);
    stem.position.set(0, -0.014, -0.003);
    stem.rotation.x = 0.22;
    bud.add(stem);

    const tip = new THREE.Mesh(budTipGeo, darkIcMat);
    tip.position.set(-side * 0.006, 0.0, 0.007);
    tip.scale.set(0.75, 0.85, 1.0);
    bud.add(tip);

    earbudsGroup.add(bud);
  });

  // Dashed Bluetooth audio link line from phone to earbuds
  const linkCurve = new THREE.QuadraticBezierCurve3(
    new THREE.Vector3(0.036, 0.052, 0.006),
    new THREE.Vector3(0.076, 0.078, 0.018),
    new THREE.Vector3(0.096, 0.068, 0.022),
  );
  const linkPoints = linkCurve.getPoints(24);
  const linkGeo = trackGeo(new THREE.BufferGeometry().setFromPoints(linkPoints));
  const linkMat = trackMat(
    new THREE.LineDashedMaterial({
      color: 0x3b82f6,
      dashSize: 0.0065,
      gapSize: 0.0045,
      transparent: true,
      opacity: 0.82,
    }),
  );
  const linkLine = new THREE.Line(linkGeo, linkMat);
  linkLine.computeLineDistances();
  phoneAssemblyGroup.add(linkLine);

  const earbudsBaseLocalPos = earbudsGroup.position.clone();
  tagClickable(phoneAssemblyGroup, 'phone-clip', interactables);
  registerExplode(phoneAssemblyGroup, [0, 0.02, 0.095]);

  // =========================================================================
  // 6. NODE #7: LOWER CLIP-ON SONAR MODULE (HC-SR04 / RCWL-9610A) + WAVES
  // =========================================================================
  const sonarGroup = new THREE.Group();
  sonarGroup.position.set(0, 0.345, 0.024);
  tiltPivot.add(sonarGroup);
  componentGroups['sonar-module'] = sonarGroup;

  // Clip sleeve hugging the lower red reflective shaft zone
  const sonarClipGeo = trackGeo(new THREE.CylinderGeometry(0.0146, 0.0146, 0.044, 18));
  const sonarClip = new THREE.Mesh(sonarClipGeo, sonarShellMaterial);
  sonarClip.position.set(0, 0, -0.024);
  sonarGroup.add(sonarClip);

  // Streamlined pill/cylindrical outer sonar pod
  const podShape = createRoundedRectShape(0.056, 0.029, 0.014);
  const podGeo = trackGeo(
    new THREE.ExtrudeGeometry(podShape, {
      depth: 0.022,
      bevelEnabled: true,
      bevelThickness: 0.0035,
      bevelSize: 0.003,
      bevelSegments: 2,
      curveSegments: 10,
    }),
  );
  podGeo.center();
  const podMesh = new THREE.Mesh(podGeo, sonarShellMaterial);
  podMesh.renderOrder = 3;
  sonarGroup.add(podMesh);

  // Internal blue HC-SR04 / RCWL-9610A PCB (visible in X-Ray & behind transducers)
  const sonarPcbMat = trackMat(new THREE.MeshStandardMaterial({ color: 0x1d4ed8, roughness: 0.42, metalness: 0.14 }));
  highlightMaterials['sonar-module'].push(sonarPcbMat, sonarShellMaterial);
  const sonarPcbGeo = trackGeo(new THREE.BoxGeometry(0.046, 0.021, 0.002));
  const sonarPcb = new THREE.Mesh(sonarPcbGeo, sonarPcbMat);
  sonarPcb.position.set(0, 0, 0.002);
  sonarGroup.add(sonarPcb);

  // Two brushed metallic ultrasonic transducer "eyes" facing forward (+Z)
  const sonarChromeMat = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0xe2e8f0,
      roughness: 0.18,
      metalness: 0.9,
    }),
  );
  const eyeShellGeo = trackGeo(new THREE.CylinderGeometry(0.0092, 0.0092, 0.013, 20));
  eyeShellGeo.rotateX(Math.PI / 2);
  const eyeMeshGeo = trackGeo(new THREE.CircleGeometry(0.0076, 20));
  const eyeMeshMat = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0xffffff,
      map: textures.sonarMeshMap,
      roughness: 0.35,
      metalness: 0.65,
    }),
  );
  highlightMaterials['sonar-module'].push(sonarChromeMat);

  [-0.0145, 0.0145].forEach((ex) => {
    const eyeCan = new THREE.Mesh(eyeShellGeo, sonarChromeMat);
    eyeCan.position.set(ex, 0, 0.0155);
    sonarGroup.add(eyeCan);

    const grille = new THREE.Mesh(eyeMeshGeo, eyeMeshMat);
    grille.position.set(ex, 0, 0.0222);
    sonarGroup.add(grille);
  });

  // Concentric translucent sonar wave rings emitted along +Z when obstacle < 60 cm
  const sonarWaves: SonarWaveRing[] = [];
  const waveRingGeo = trackGeo(new THREE.RingGeometry(0.022, 0.0265, 28));
  for (let i = 0; i < 4; i++) {
    const wMat = trackMat(
      new THREE.MeshBasicMaterial({
        color: 0x0ea5e9,
        transparent: true,
        opacity: 0,
        side: THREE.DoubleSide,
        depthWrite: false,
      }),
    );
    const ring = new THREE.Mesh(waveRingGeo, wMat);
    ring.position.set(0, 0, 0.032);
    ring.visible = false;
    sonarGroup.add(ring);
    sonarWaves.push({
      mesh: ring,
      material: wMat,
      phaseOffset: i / 4,
    });
  }

  tagClickable(sonarGroup, 'sonar-module', interactables);
  registerExplode(sonarGroup, [0, 0, 0.072]);

  return {
    root,
    tiltPivot,
    explodableParts,
    shellMaterials: [enclosureMat, redBandMat],
    coverMaterial,
    shaftMaterial,
    handleMaterial,
    sonarShellMaterial,
    wireGroup,
    vibroGroup,
    vibroBaseLocalPos,
    earbudsGroup,
    earbudsBaseLocalPos,
    leftLedMat,
    rightLedMat,
    leftHalo,
    rightHalo,
    sonarWaves,
    interactables,
    componentGroups,
    highlightMaterials,
    dispose: () => {
      geometries.forEach((g) => g.dispose());
      materials.forEach((m) => m.dispose());
    },
  };
}
