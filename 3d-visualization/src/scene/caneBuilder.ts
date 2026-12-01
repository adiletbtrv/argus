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
  motorRotor: THREE.Group;
  leftLedMat: THREE.MeshStandardMaterial;
  rightLedMat: THREE.MeshStandardMaterial;
  leftHalo: THREE.Sprite;
  rightHalo: THREE.Sprite;
  sonarWaves: SonarWaveRing[];
  interactables: THREE.Object3D[];
  assembledPickTargets: THREE.Object3D[];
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
    'power-board': [],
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

  // Millimetre dimensions in cane-local coordinates, with forward on -Z.
  const mm = (value: number) => value / 1000;
  const boxY = 902.5;
  const powerFeed = 952;
  const sonarFeed = 841;
  const lowerFeed = 108;

  function block(parent: THREE.Object3D, material: THREE.Material, size: number[], at: number[]) {
    const mesh = new THREE.Mesh(trackGeo(new THREE.BoxGeometry(mm(size[0]), mm(size[1]), mm(size[2]))), material);
    mesh.position.set(mm(at[0]), mm(at[1]), mm(at[2]));
    parent.add(mesh);
    return mesh;
  }

  function sleeve(parent: THREE.Object3D, material: THREE.Material, inner: number, outer: number,
    length: number, at: number[], start = 0, sweep = Math.PI * 2) {
    const profile = [[inner, -length / 2], [outer, -length / 2], [outer, length / 2],
      [inner, length / 2], [inner, -length / 2]].map(([r, y]) => new THREE.Vector2(mm(r), mm(y)));
    const mesh = new THREE.Mesh(trackGeo(new THREE.LatheGeometry(profile, 36, start, sweep)), material);
    mesh.position.set(mm(at[0]), mm(at[1]), mm(at[2]));
    parent.add(mesh);
    return mesh;
  }

  function clamp(parent: THREE.Object3D, y: number, length: number, side: number) {
    sleeve(parent, matteDarkClipMat, 9, 13, length, [0, y, 0], Math.PI / 2 + 0.15, 2 * Math.PI - 0.30);
    for (const z of [-3, 3]) block(parent, matteDarkClipMat, [6, length, 4], [14, y, z]);
    block(parent, chromeMat, [3, 3, 11], [15, y, 0]);
    block(parent, matteDarkClipMat, [20, Math.min(length, 18), 7], [0, y, side * 13.5]);
  }

  function panel(parent: THREE.Object3D, material: THREE.Material, width: number, height: number,
    depth: number, at: number[], holes: Array<[number, number, number, number]>, radius = 0) {
    const shape = createRoundedRectShape(mm(width), mm(height), mm(radius));
    for (const [x, y, w, h] of holes) {
      const hole = new THREE.Path();
      hole.moveTo(mm(x - w / 2), mm(y - h / 2));
      hole.lineTo(mm(x - w / 2), mm(y + h / 2));
      hole.lineTo(mm(x + w / 2), mm(y + h / 2));
      hole.lineTo(mm(x + w / 2), mm(y - h / 2));
      hole.closePath();
      shape.holes.push(hole);
    }
    const mesh = new THREE.Mesh(trackGeo(new THREE.ExtrudeGeometry(shape, {
      depth: mm(depth), bevelEnabled: false, curveSegments: 8,
    })), material);
    mesh.position.set(mm(at[0]), mm(at[1]), mm(at[2]));
    parent.add(mesh);
    return mesh;
  }

  const shaftGroup = new THREE.Group();
  tiltPivot.add(shaftGroup);
  function tube(from: number, to: number, start?: number, sweep?: number) {
    sleeve(shaftGroup, shaftMaterial, 7.5, 9, to - from, [0, (from + to) / 2, 0], start, sweep).renderOrder = 2;
  }
  let tubeFrom = 3;
  for (const feed of [lowerFeed, sonarFeed, powerFeed]) {
    tube(tubeFrom, feed - 4);
    tube(feed - 4, feed + 4, Math.PI + 0.5, 2 * Math.PI - 1);
    tubeFrom = feed + 4;
    sleeve(shaftGroup, rubberTipMat, 3.2, 4.2, 2, [0, feed, -9]).rotation.x = Math.PI / 2;
  }
  tube(tubeFrom, 1043);
  sleeve(shaftGroup, redBandMat, 9, 9.3, 155, [0, 205, 0]).renderOrder = 3;

  const tipGroup = new THREE.Group();
  tiltPivot.add(tipGroup);
  const tip = [[0, 0], [9, 0], [13, 5], [13.5, 13], [11, 43], [9, 43], [9, 3], [0, 3]]
    .map(([r, y]) => new THREE.Vector2(mm(r), mm(y)));
  tipGroup.add(new THREE.Mesh(trackGeo(new THREE.LatheGeometry(tip, 28)), rubberTipMat));
  sleeve(tipGroup, anodizedAluminumMat, 9, 11.2, 6, [0, 44, 0]);
  registerExplode(tipGroup, [0, -0.07, 0]);

  const grip = new THREE.Group();
  grip.position.y = 1.020;
  tiltPivot.add(grip);
  block(grip, handleMaterial, [40, 100, 2], [0, 50, 18]);
  block(grip, handleMaterial, [2, 100, 36], [-19, 50, -1]);
  panel(grip, handleMaterial, 36, 100, 2, [20, 50, -1],
    [[-1, -31, 9, 12]]).rotation.y = -Math.PI / 2;
  const batteryLid = new THREE.Group();
  grip.add(batteryLid);
  panel(batteryLid, handleMaterial, 40, 100, 2, [0, 50, -19], [], 2);
  for (const x of [-15, 15]) for (const y of [5, 95]) {
    block(batteryLid, chromeMat, [2.8, 2.8, 0.8], [x, y, -19.2]);
  }
  registerExplode(batteryLid, [0, 0, -0.092]);
  sleeve(grip, handleMaterial, 14, 17, 73, [0, 136.5, 0]);
  for (const y of [113, 124, 135, 146, 157, 168]) {
    const ring = new THREE.Mesh(trackGeo(new THREE.TorusGeometry(0.017, 0.00065, 8, 32)), matteDarkClipMat);
    ring.rotation.x = Math.PI / 2;
    ring.position.y = mm(y);
    grip.add(ring);
  }
  const cap = new THREE.Group();
  grip.add(cap);
  const guide = [[5.2, 173], [17, 173], [17, 180], [8, 180], [5.2, 173]]
    .map(([r, y]) => new THREE.Vector2(mm(r), mm(y)));
  cap.add(new THREE.Mesh(trackGeo(new THREE.LatheGeometry(guide, 32)), anodizedAluminumMat));
  block(cap, matteDarkClipMat, [3.6, 1, 2.2], [0, 180.5, -11.5]);
  registerExplode(cap, [0, 0.036, 0]);
  sleeve(shaftGroup, anodizedAluminumMat, 9, 11, 50, [0, 1018, 0]);
  registerExplode(grip, [0, 0.072, 0]);

  // Two turn LEDs with provisional colors. The 470 Ω resistors mount on the power board.
  const turnLedsGroup = new THREE.Group();
  turnLedsGroup.position.set(0, 0.862, -0.032);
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

  const ledBezelGeo = trackGeo(new THREE.CylinderGeometry(0.0032, 0.0035, 0.0045, 16));
  ledBezelGeo.rotateX(Math.PI / 2);
  const ledDomeGeo = trackGeo(new THREE.SphereGeometry(0.00265, 14, 10, 0, Math.PI * 2, 0, Math.PI * 0.65));
  ledDomeGeo.rotateX(Math.PI / 2);

  // Left LED assembly (-X, +Z shoulder)
  const leftLedUnit = new THREE.Group();
  leftLedUnit.position.x = -0.032;
  leftLedUnit.rotation.y = -Math.PI / 2;
  leftLedUnit.add(new THREE.Mesh(ledBezelGeo, chromeMat));
  const leftDome = new THREE.Mesh(ledDomeGeo, leftLedMat);
  leftDome.position.z = 0.0012;
  leftLedUnit.add(leftDome);
  turnLedsGroup.add(leftLedUnit);

  // Right LED assembly (+X, +Z shoulder)
  const rightLedUnit = new THREE.Group();
  rightLedUnit.position.x = 0.032;
  rightLedUnit.rotation.y = Math.PI / 2;
  rightLedUnit.add(new THREE.Mesh(ledBezelGeo, chromeMat));
  const rightDome = new THREE.Mesh(ledDomeGeo, rightLedMat);
  rightDome.position.z = 0.0012;
  rightLedUnit.add(rightDome);
  turnLedsGroup.add(rightLedUnit);

  // Two 470 Ohm current-limiting resistors (Yellow-Violet-Brown) behind LEDs
  const r470Left = createAxialResistor(geometries, materials, [0xeab308, 0x7c3aed, 0x92400e], chromeMat);
  r470Left.position.set(-0.0085, -0.012, 0.004);
  r470Left.rotation.z = Math.PI / 2;

  const r470Right = createAxialResistor(geometries, materials, [0xeab308, 0x7c3aed, 0x92400e], chromeMat);
  r470Right.position.set(0.0085, -0.012, 0.004);
  r470Right.rotation.z = Math.PI / 2;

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
  leftHalo.position.x = -0.035;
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
  rightHalo.position.x = 0.035;
  rightHalo.scale.set(0.055, 0.055, 1);
  turnLedsGroup.add(rightHalo);

  tagClickable(turnLedsGroup, 'turn-leds', interactables);

  // The eccentric motor remains with the grip; the switching circuit mounts in the enclosure.
  const vibroGroup = new THREE.Group();
  vibroGroup.position.y = 0.112;
  grip.add(vibroGroup);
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
  const motorRotor = new THREE.Group();
  motorRotor.position.y = 0.0265;
  eccMesh.position.x = 0.001;
  motorRotor.add(eccMesh);
  vibroGroup.add(motorRotor);
  tagClickable(vibroGroup, 'vibro-driver', interactables);

  const driverGroup = new THREE.Group();
  componentGroups['power-board'] = driverGroup;

  // Compact driver sub-PCB on the carrier
  const vibroPcbMat = trackMat(new THREE.MeshStandardMaterial({ color: 0x0f766e, roughness: 0.5, metalness: 0.15 }));
  highlightMaterials['power-board'].push(vibroPcbMat);
  const vibroPcbGeo = trackGeo(new THREE.BoxGeometry(0.014, 0.022, 0.002));
  const vibroPcb = new THREE.Mesh(vibroPcbGeo, vibroPcbMat);
  vibroPcb.position.set(0, -0.012, 0);
  driverGroup.add(vibroPcb);

  // SS8050 TO-92 transistor (flat D-cylinder)
  const to92Geo = trackGeo(new THREE.CylinderGeometry(0.0025, 0.0025, 0.005, 10, 1, false, 0, Math.PI));
  const ss8050 = new THREE.Mesh(to92Geo, darkIcMat);
  ss8050.position.set(-0.0032, -0.009, 0.0028);
  driverGroup.add(ss8050);

  // 1N4007 flyback diode (black cylinder with silver cathode ring)
  const diodeGeo = trackGeo(new THREE.CylinderGeometry(0.0014, 0.0014, 0.0065, 10));
  const diode = new THREE.Mesh(diodeGeo, darkIcMat);
  diode.position.set(0.0034, -0.011, 0.0026);
  driverGroup.add(diode);
  const diodeStripeGeo = trackGeo(new THREE.CylinderGeometry(0.00146, 0.00146, 0.0012, 10));
  const diodeStripe = new THREE.Mesh(diodeStripeGeo, chromeMat);
  diodeStripe.position.set(0.0034, -0.009, 0.0026);
  driverGroup.add(diodeStripe);

  // 1 kOhm base resistor (Brown-Black-Red)
  const r1kVibro = createAxialResistor(geometries, materials, [0x92400e, 0x111827, 0xdc2626], chromeMat);
  r1kVibro.position.set(0, -0.018, 0.0024);
  driverGroup.add(r1kVibro);

  tagClickable(driverGroup, 'power-board', interactables);

  const boxMainGroup = new THREE.Group();
  boxMainGroup.position.set(0, mm(boxY), -0.017);
  tiltPivot.add(boxMainGroup);
  panel(boxMainGroup, enclosureMat, 62, 165, 2.5, [0, 0, -2.5],
    [[0, powerFeed - boxY, 9, 10], [0, sonarFeed - boxY, 9, 10]], 3);

  for (const side of [-1, 1]) {
    const holes: Array<[number, number, number, number]> = [[1, 862 - boxY, 6.4, 6.4]];
    if (side === 1) holes.push([3, 947 - boxY, 9, 14]);
    panel(boxMainGroup, enclosureMat, 27, 165, 2.5, [side === 1 ? 31 : -28.5, 0, -16],
      holes).rotation.y = -Math.PI / 2;
    clamp(shaftGroup, boxY + side * 72, 14, -1);
    block(boxMainGroup, enclosureMat, [57, 2.5, 27], [0, side * 81.25, -16]);
  }

  const boxCoverGroup = new THREE.Group();
  boxCoverGroup.position.set(0, mm(boxY), -0.049);
  tiltPivot.add(boxCoverGroup);
  panel(boxCoverGroup, coverMaterial, 62, 165, 2.5, [0, 0, 0], [], 3).renderOrder = 4;
  for (const x of [-26, 26]) for (const y of [-76, 76]) {
    block(boxCoverGroup, chromeMat, [3, 3, 1], [x, y, 0]);
  }
  registerExplode(boxCoverGroup, [0, 0, -0.18]);

  const logicBoard = new THREE.Group();
  const powerBoard = new THREE.Group();
  const carrierMat = trackMat(new THREE.MeshStandardMaterial({ color: 0x155e63, roughness: 0.54 }));
  for (const [board, y] of [[logicBoard, 940.5], [powerBoard, 864.5]] as const) {
    board.position.set(0, mm(y), -0.0255);
    tiltPivot.add(board);
    const carrier = block(board, carrierMat, [50, 70, 1.6], [0, 0, 0]);
    tagClickable(carrier, board === logicBoard ? 'arduino-nano' : 'power-board', interactables);
    for (const x of [-22, 22]) for (const dy of [-32, 32]) {
      sleeve(boxMainGroup, chromeMat, 1.45, 2.3, 5, [x, y - boxY + dy, -5]).rotation.x = Math.PI / 2;
      block(board, chromeMat, [3, 3, 0.6], [x, dy, -1.05]);
    }
  }
  registerExplode(logicBoard, [-0.022, 0.048, -0.088]);
  registerExplode(powerBoard, [0.022, -0.041, -0.088]);
  powerBoard.add(driverGroup);
  driverGroup.position.set(0, 0.009, -0.005);
  driverGroup.rotation.y = Math.PI;
  for (const [resistor, x] of [[r470Left, -15], [r470Right, 15]] as const) {
    resistor.position.set(mm(x), -0.009, -0.002);
    powerBoard.add(resistor);
  }
  for (const x of [-5, 5]) block(driverGroup, chromeMat, [1.5, 14, 4.1], [x, -11, -2.1]);
  const filterCap = sleeve(powerBoard, darkIcMat, 0, 3.3, 6.5, [-10, 20, -4.05]);
  filterCap.rotation.x = Math.PI / 2;
  sleeve(powerBoard, chromeMat, 0, 3.1, 0.45, [-10, 20, -7.52]).rotation.x = Math.PI / 2;

  // --- NODE #1: Arduino Nano Type-C (Top center inside box) ---
  const arduinoGroup = new THREE.Group();
  arduinoGroup.position.set(0.00725, 0.0065, -0.0045);
  arduinoGroup.rotation.z = -Math.PI / 2;
  logicBoard.add(arduinoGroup);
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

  const arduinoPcbGeo = trackGeo(new THREE.BoxGeometry(0.0185, 0.039, 0.0022));
  arduinoGroup.add(new THREE.Mesh(arduinoPcbGeo, arduinoPcbMat));

  // ATmega328P QFP-32 rotated 45 deg
  const mcuGeo = trackGeo(new THREE.BoxGeometry(0.0072, 0.0072, 0.0016));
  const mcu = new THREE.Mesh(mcuGeo, darkIcMat);
  mcu.position.set(0, 0.003, -0.0018);
  mcu.rotation.z = Math.PI / 4;
  arduinoGroup.add(mcu);

  // Model the hollow shell at the edge opening.
  for (const side of [-1, 1]) {
    block(arduinoGroup, chromeMat, [9.2, 7, 0.55], [0, 19.75, -2.4 + side * 1.55]);
    block(arduinoGroup, chromeMat, [0.55, 7, 2.6], [side * 4.4, 19.75, -2.4]);
  }
  block(arduinoGroup, darkIcMat, [8.2, 1, 2.5], [0, 16.4, -2.4]);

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

  // Power tray inside the grip
  const batteryGroup = new THREE.Group();
  batteryGroup.position.y = 0.059;
  grip.add(batteryGroup);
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
  const shieldPcbGeo = trackGeo(new THREE.BoxGeometry(0.029, 0.098, 0.0016));
  const shieldPcb = new THREE.Mesh(shieldPcbGeo, shieldPcbMat);
  shieldPcb.position.z = 0.011;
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

  const chargeSocket = new THREE.Group();
  grip.add(chargeSocket);
  for (const side of [-1, 1]) {
    block(chargeSocket, chromeMat, [9, 5, 0.6], [0, 174, side * 1.45]);
    block(chargeSocket, chromeMat, [0.6, 5, 2.3], [side * 4.3, 174, 0]);
  }
  block(chargeSocket, darkIcMat, [8, 0.8, 2.3], [0, 171.1, 0]);
  block(grip, darkIcMat, [2.6, 12, 9], [18.8, 19, 0]);
  block(grip, chromeMat, [6, 2.4, 2.4], [21.3, 20, 0]).rotation.z = 0.30;
  tagClickable(chargeSocket, 'battery-shield', interactables);

  // 5V boost inductor cube
  const inductorGeo = trackGeo(new THREE.BoxGeometry(0.0065, 0.0065, 0.004));
  const inductor = new THREE.Mesh(inductorGeo, darkIcMat);
  inductor.position.set(0, -0.043, 0.006);
  batteryGroup.add(inductor);
  for (const x of [-15.5, 15.5]) block(batteryGroup, anodizedAluminumMat, [2, 94, 3], [x, 0, 12.5]);
  const motorBand = sleeve(grip, anodizedAluminumMat, 6.2, 7.2, 5, [0, 124, 0]);
  motorBand.rotation.y = Math.PI / 6;
  block(grip, matteDarkClipMat, [15, 5, 8], [0, 124, 9.5]);

  tagClickable(batteryGroup, 'battery-shield', interactables);

  // MPU6050 with a marked roll axis on the logic board.
  const mpuGroup = new THREE.Group();
  mpuGroup.position.set(0.013, -0.020, -0.004);
  logicBoard.add(mpuGroup);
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

  const rollAxis = block(mpuGroup, chromeMat, [9, 0.55, 0.22], [0, 7, -1.15]);
  const arrowTip = block(mpuGroup, chromeMat, [2.4, 0.55, 0.22], [3.7, 7.7, -1.15]);
  arrowTip.rotation.z = -Math.PI / 4;
  rollAxis.userData.axis = 'X';
  tagClickable(mpuGroup, 'mpu6050', interactables);

  // HC-05 and its RXD divider on the logic board.
  const hc05Group = new THREE.Group();
  hc05Group.position.set(-0.012, -0.006, -0.004);
  logicBoard.add(hc05Group);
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

  // =========================================================================
  // 5. NODE #8: 3D SMARTPHONE CLIP + SMARTPHONE (EYES-FREE UI) + WIRELESS EARBUDS
  // =========================================================================
  const phoneAssemblyGroup = new THREE.Group();
  phoneAssemblyGroup.position.set(0, 0.770, 0.086);
  const phonePitch = -THREE.MathUtils.degToRad(55);
  tiltPivot.add(phoneAssemblyGroup);
  componentGroups['phone-clip'] = phoneAssemblyGroup;

  // 3D-printed shaft clamp & angled bracket
  clamp(shaftGroup, 770, 50, 1);
  sleeve(phoneAssemblyGroup, anodizedAluminumMat, 1.6, 7, 17, [0, 0, -61]).rotation.z = Math.PI / 2;
  block(phoneAssemblyGroup, chromeMat, [20, 3, 3], [0, 0, -61]);
  block(phoneAssemblyGroup, matteDarkClipMat, [16, 12, 55], [0, 0, -33]);

  const cradleBackGeo = trackGeo(new THREE.BoxGeometry(0.084, 0.036, 0.007));
  const cradleBack = new THREE.Mesh(cradleBackGeo, matteDarkClipMat);
  cradleBack.position.set(0, -0.004, -0.006);
  cradleBack.rotation.x = phonePitch;
  phoneAssemblyGroup.add(cradleBack);

  const jawGeo = trackGeo(new THREE.BoxGeometry(0.006, 0.036, 0.018));
  [-0.041, 0.041].forEach((jx) => {
    const jaw = new THREE.Mesh(jawGeo, matteDarkClipMat);
    jaw.position.set(jx, -0.004, 0.001);
    jaw.rotation.x = phonePitch;
    phoneAssemblyGroup.add(jaw);
  });

  // The rear camera points slightly down when the cane is pitched forward in use.
  const phoneTiltGroup = new THREE.Group();
  phoneTiltGroup.rotation.x = phonePitch;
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

  tagClickable(phoneAssemblyGroup, 'phone-clip', interactables);
  registerExplode(phoneAssemblyGroup, [0, 0.02, 0.095]);

  // =========================================================================
  // 6. NODE #7: LOWER CLIP-ON SONAR MODULE (HC-SR04 / RCWL-9610A) + WAVES
  // =========================================================================
  const sonarGroup = new THREE.Group();
  sonarGroup.position.set(0, 0.110, -0.034);
  sonarGroup.rotation.set(Math.PI / 4, Math.PI, 0, 'YXZ');
  tiltPivot.add(sonarGroup);
  componentGroups['sonar-module'] = sonarGroup;

  // Lower bracket stays on the tube. The pod unplugs at its rear cable entry.
  clamp(shaftGroup, 75, 10, -1);
  clamp(shaftGroup, 135, 10, -1);
  block(shaftGroup, matteDarkClipMat, [4, 70, 3], [-10, 105, -16]);
  block(shaftGroup, matteDarkClipMat, [4, 70, 3], [10, 105, -16]);
  block(shaftGroup, matteDarkClipMat, [22, 11, 14], [0, 120, -22]).rotation.x = -0.55;
  const sonarCover = new THREE.Group();
  sonarGroup.add(sonarCover);
  for (const x of [-24, 24]) block(sonarGroup, sonarShellMaterial, [2, 24, 19], [x, 0, 8]);
  for (const y of [-11, 11]) block(sonarGroup, sonarShellMaterial, [46, 2, 19], [0, y, 8]);
  panel(sonarGroup, sonarShellMaterial, 46, 20, 2, [0, 0, -2], [[0, -6, 9, 5]], 2);
  const face = createRoundedRectShape(0.050, 0.024, 0.004);
  for (const x of [-0.013, 0.013]) {
    const opening = new THREE.Path();
    opening.absarc(x, 0, 0.008, 0, 2 * Math.PI, true);
    face.holes.push(opening);
  }
  const faceMesh = new THREE.Mesh(trackGeo(new THREE.ExtrudeGeometry(face,
    { depth: 0.002, bevelEnabled: false, curveSegments: 18 })), sonarShellMaterial);
  faceMesh.position.z = 0.017;
  sonarCover.add(faceMesh);
  registerExplode(sonarCover, [0, 0, 0.045]);

  // Internal blue HC-SR04 / RCWL-9610A PCB (visible in X-Ray & behind transducers)
  const sonarPcbMat = trackMat(new THREE.MeshStandardMaterial({ color: 0x1d4ed8, roughness: 0.42, metalness: 0.14 }));
  highlightMaterials['sonar-module'].push(sonarPcbMat, sonarShellMaterial);
  const sonarPcbGeo = trackGeo(new THREE.BoxGeometry(0.045, 0.020, 0.002));
  const sonarPcb = new THREE.Mesh(sonarPcbGeo, sonarPcbMat);
  sonarPcb.position.set(0, 0, 0.002);
  sonarGroup.add(sonarPcb);

  // The transducers point along the pod's local +Z.
  const sonarChromeMat = trackMat(
    new THREE.MeshStandardMaterial({
      color: 0xe2e8f0,
      roughness: 0.18,
      metalness: 0.9,
    }),
  );
  const eyeShellGeo = trackGeo(new THREE.CylinderGeometry(0.00785, 0.00785, 0.013, 20));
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

  [-0.013, 0.013].forEach((ex) => {
    const eyeCan = new THREE.Mesh(eyeShellGeo, sonarChromeMat);
    eyeCan.position.set(ex, 0, 0.0105);
    sonarGroup.add(eyeCan);

    const grille = new THREE.Mesh(eyeMeshGeo, eyeMeshMat);
    grille.position.set(ex, 0, 0.01715);
    sonarGroup.add(grille);
  });

  // Concentric wave rings travel along the pod's local +Z.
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
  registerExplode(sonarGroup, [0, 0.015, -0.088]);

  // Connector pairs are coincident when assembled. Each half and its cable are
  // built in the coordinates of the part that carries them during disassembly.
  type Point = [number, number, number];
  const powerColors = [0xef4444, 0x1e293b, 0xf59e0b, 0xa855f7];
  const sonarColors = [0xef4444, 0x1e293b, 0x22c55e, 0x38bdf8];
  const cableMaterials = new Map<number, THREE.MeshStandardMaterial>();
  tiltPivot.updateMatrixWorld(true);

  function localPoint(parent: THREE.Object3D, point: Point) {
    return parent.worldToLocal(new THREE.Vector3(...point.map(mm) as Point));
  }

  function worldPoint(parent: THREE.Object3D, point: Point): Point {
    const vector = parent.localToWorld(new THREE.Vector3(...point.map(mm) as Point));
    return vector.multiplyScalar(1000).toArray();
  }

  function line(parent: THREE.Object3D, color: number, points: Point[]) {
    let material = cableMaterials.get(color);
    if (!material) {
      material = trackMat(new THREE.MeshStandardMaterial({ color, roughness: 0.52 }));
      cableMaterials.set(color, material);
    }
    const vertices = points.map((point) => localPoint(parent, point));
    // Straight channels preserve the clearance at the tube and box openings.
    const curve = new THREE.CurvePath<THREE.Vector3>();
    for (let index = 1; index < vertices.length; index++) {
      curve.add(new THREE.LineCurve3(vertices[index - 1], vertices[index]));
    }
    parent.add(new THREE.Mesh(trackGeo(new THREE.TubeGeometry(curve, points.length * 7, 0.00047, 5)), material));
  }

  function contact(parent: THREE.Object3D, at: Point, axis: 1 | 2, side: -1 | 1, count = 4) {
    const center = [...at] as Point;
    center[axis] += side * 1.35;
    const size: Point = [count * 1.32 + 2, 3.8, 3.8];
    size[axis] = 2.7;
    const local = localPoint(parent, center).multiplyScalar(1000).toArray();
    const body = block(parent, darkIcMat, size, local);
    body.quaternion.copy(parent.getWorldQuaternion(new THREE.Quaternion()).invert());
    body.name = 'Разъём жгута';
    for (let index = 0; index < count; index++) {
      const pin = [...at] as Point;
      pin[0] += (index - (count - 1) / 2) * 1.32;
      block(parent, goldPinMat, [0.74, 0.74, 0.74], localPoint(parent, pin).multiplyScalar(1000).toArray());
    }
  }

  function bundle(parent: THREE.Object3D, colors: number[], route: Point[]) {
    colors.forEach((color, index) => {
      const offset = (index - (colors.length - 1) / 2) * 1.32;
      line(parent, color, route.map(([x, y, z]) => [x + offset, y, z]));
    });
  }

  const gripPlug: Point = [0, 1043, 0];
  const powerPlug: Point = [0, powerFeed, -23];
  const sonarPlug: Point = [0, sonarFeed, -23];
  const podPlug = worldPoint(sonarGroup, [0, -6, -2.5]);
  const logicPlug: Point = [13, 902.5, -31.5];
  const ledPlug: Point = [0, 857, -32.5];

  contact(grip, gripPlug, 1, 1);
  contact(shaftGroup, gripPlug, 1, -1);
  contact(shaftGroup, powerPlug, 2, 1);
  contact(powerBoard, powerPlug, 2, -1);
  contact(shaftGroup, sonarPlug, 2, 1);
  contact(powerBoard, sonarPlug, 2, -1);
  contact(shaftGroup, podPlug, 2, 1);
  contact(sonarGroup, podPlug, 2, -1);
  contact(logicBoard, logicPlug, 1, 1, 6);
  contact(powerBoard, logicPlug, 1, -1, 6);
  contact(turnLedsGroup, ledPlug, 2, -1);
  contact(powerBoard, ledPlug, 2, 1);

  bundle(shaftGroup, powerColors, [gripPlug, [0, 959, 0], [0, powerFeed, -3], powerPlug]);
  bundle(shaftGroup, sonarColors, [podPlug, [0, lowerFeed, -17], [0, lowerFeed, -3], [0, 114, 0],
    [0, 835, 0], [0, sonarFeed, -3], sonarPlug]);
  bundle(sonarGroup, sonarColors, [podPlug, worldPoint(sonarGroup, [0, -6, 1])]);
  for (let index = 0; index < sonarColors.length; index++) {
    block(sonarGroup, goldPinMat, [0.8, 1.8, 1.3], [(1.5 - index) * 1.32, -6, 1]);
  }

  bundle(powerBoard, powerColors, [powerPlug, [0, powerFeed, -23.2], [0, 923, -23.2],
    [0, 895, -29], [0, 884, -31.5]]);
  bundle(powerBoard, sonarColors, [sonarPlug, [0, 841, -29.5], [0, 846, -31.5]]);
  bundle(powerBoard, [0xef4444, 0x1e293b, 0xf59e0b, 0xa855f7, 0x22c55e, 0x38bdf8],
    [logicPlug, [13, 888, -31.5]]);
  bundle(logicBoard, [0xef4444, 0x1e293b, 0xf59e0b, 0xa855f7, 0x22c55e, 0x38bdf8],
    [logicPlug, [13, 912, -31.5]]);
  for (const [parent, y, x, count] of [[powerBoard, 884, 0, 4], [powerBoard, 846, 0, 4],
    [powerBoard, 888, 13, 6], [logicBoard, 912, 13, 6], [powerBoard, 855, 0, 4]] as const) {
    contact(parent, [x, y, -31.5], 2, 1, count);
  }

  // Shield pads and motor tabs are local to the handle. The switch carries +5 V.
  const shieldPads: Point = [0, 1063, 11.8];
  const switchPads: Point = [17.5, 1039, 0];
  const motorTabs: Point = [0, 1133, 0];
  contact(batteryGroup, shieldPads, 2, 1, 3);
  contact(grip, switchPads, 1, 1, 2);
  contact(vibroGroup, motorTabs, 1, 1, 2);
  line(grip, powerColors[0], [[-1.98, 1043, 0], [-2, 1045, -13], [10, 1047, -13],
    [16, 1044, -5], [16.84, 1039, 0]]);
  line(grip, powerColors[0], [[18.16, 1039, 0], [16, 1054, 12], [0, 1062, 14], [-1.32, 1063, 11.8]]);
  line(grip, powerColors[0], [[18.16, 1039, 0], [15.5, 1052, -12], [11.5, 1122, -6], [-0.66, 1133, 0]]);
  line(grip, powerColors[1], [[-0.66, 1043, 0], [-0.66, 1047, 12.5], [0, 1063, 11.8]]);
  line(grip, powerColors[2], [[0.66, 1043, 0], [0.66, 1048, 13.5], [1.32, 1063, 11.8]]);
  line(grip, powerColors[3], [[1.98, 1043, 0], [12, 1050, -12], [10, 1123, -7], [0.66, 1133, 0]]);
  contact(chargeSocket, [0, 1191, 0], 1, 1, 2);
  line(grip, powerColors[0], [[-0.66, 1191, 0], [-9, 1180, 4], [-9, 1131, 5], [-10, 1125, 11.8]]);
  line(grip, powerColors[1], [[0.66, 1191, 0], [-8, 1180, 5], [-8, 1131, 6], [-8.68, 1125, 11.8]]);
  contact(batteryGroup, [-9.34, 1125, 11.8], 2, 1, 2);

  for (const side of [-1, 1]) {
    const signalColor = side === -1 ? 0x22c55e : 0xf59e0b;
    const signalPin = side === -1 ? -1.98 : 0.66;
    line(turnLedsGroup, signalColor, [[signalPin, 857, -32.5], [side * 10, 856, -31],
      [side * 19, 860, -31], [side * 29.8, 862, -31]]);
    line(turnLedsGroup, 0x1e293b, [[signalPin + 1.32, 857, -32.5], [side * 10, 858, -33],
      [side * 19, 861, -33], [side * 29.8, 862, -33]]);
    block(turnLedsGroup, goldPinMat, [1.8, 0.8, 0.8], [side * 29.6, 0, 1]);
    block(turnLedsGroup, goldPinMat, [1.8, 0.8, 0.8], [side * 29.6, 0, -1]);
  }
  bundle(powerBoard, [0x22c55e, 0x1e293b, 0xf59e0b, 0x1e293b],
    [ledPlug, [0, 855, -31.5]]);

  return {
    root,
    tiltPivot,
    explodableParts,
    assembledPickTargets: [...new Set([
      ...interactables,
      ...boxMainGroup.children,
      ...boxCoverGroup.children,
      ...grip.children.filter((child) => child instanceof THREE.Mesh),
      ...batteryLid.children,
    ])],
    shellMaterials: [enclosureMat, redBandMat],
    coverMaterial,
    shaftMaterial,
    handleMaterial,
    sonarShellMaterial,
    motorRotor,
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
