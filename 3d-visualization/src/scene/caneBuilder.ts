import * as THREE from 'three';
import { mergeGeometries } from 'three/addons/utils/BufferGeometryUtils.js';
import type { ComponentId } from '../data/components';
import type { ProceduralTextureSet } from './textures';

export interface ExplodablePart {
  object: THREE.Object3D;
  basePos: THREE.Vector3;
  explodeOffset: THREE.Vector3;
  carrier: boolean;
}

// Boards clear the rim before separating sideways. Reversing the timeline seats them first.
export function poseAssembly(parts: ExplodablePart[], progress: number) {
  for (const { object, basePos, explodeOffset, carrier } of parts) {
    const lift = carrier ? THREE.MathUtils.clamp((progress - 0.15) / 0.85, 0, 1) : progress;
    const spread = carrier ? THREE.MathUtils.clamp((lift - 0.38) / 0.62, 0, 1) : progress;
    object.position.set(
      basePos.x + explodeOffset.x * spread,
      basePos.y + explodeOffset.y * spread,
      basePos.z + explodeOffset.z * lift,
    );
  }
}

export interface SonarWaveRing {
  mesh: THREE.Mesh;
  material: THREE.MeshBasicMaterial;
  phaseOffset: number;
}

export interface CaneRig {
  root: THREE.Group;
  shadow: THREE.Group;
  trim: THREE.Object3D[];
  internals: THREE.Object3D[];
  tiltPivot: THREE.Group;
  explodableParts: ExplodablePart[];
  shellMaterials: THREE.MeshStandardMaterial[];
  coverMaterial: THREE.MeshStandardMaterial;
  shaftMaterials: THREE.MeshStandardMaterial[];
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

export function buildArgusCane(textures: ProceduralTextureSet, production = true): CaneRig {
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

  const internals: THREE.Object3D[] = [];
  const root = new THREE.Group();
  const tiltPivot = new THREE.Group();
  root.add(tiltPivot);

  const trim: THREE.Object3D[] = [];
  const shadow = new THREE.Group();
  tiltPivot.add(shadow);
  const soft = trackMat(new THREE.MeshBasicMaterial({
    map: textures.contactShadowMap, transparent: true, depthWrite: false,
    opacity: 0.58, toneMapped: false,
  }));
  for (const [y, w, h] of [[0.57, 0.095, 1.65], [0.975, 0.16, 0.57], [0.11, 0.14, 0.24]]) {
    const patch = new THREE.Mesh(trackGeo(new THREE.PlaneGeometry(w, h)), soft);
    patch.rotation.y = Math.PI;
    patch.position.set(-0.038, y, 0.05);
    shadow.add(patch);
  }

  const explodableParts: ExplodablePart[] = [];
  const registerExplode = (object: THREE.Object3D, offset: [number, number, number], carrier = false) => {
    explodableParts.push({
      object,
      carrier,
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
      color: 0xf9fafb,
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
      color: 0x181a1e,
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
      color: 0xece8ed,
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
      color: 0xece8ed,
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

  const accent = trackMat(new THREE.MeshStandardMaterial({
    color: 0x087bce, roughness: 0.26, metalness: 0.56,
  }));
  if (production) {
    handleMaterial.color.setHex(0x101a26);
    enclosureMat.color.setHex(0x182a40);
    coverMaterial.color.setHex(0x102035);
    sonarShellMaterial.color.setHex(0x162638);
    shaftMaterial.color.setHex(0xdce6ec);
    for (const mat of [enclosureMat, coverMaterial, sonarShellMaterial]) {
      mat.bumpMap = null;
      mat.roughness = 0.31;
      mat.metalness = 0.42;
    }
  }
  // Millimetre dimensions in cane-local coordinates, with forward on -Z.
  const mm = (value: number) => value / 1000;
  const boxY = 902.5;
  const powerFeed = 952;
  const sonarFeed = 828;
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
  shaftGroup.name = 'shaft';
  tiltPivot.add(shaftGroup);
  const shaftMaterials = [shaftMaterial];
  function tube(from: number, to: number, material = shaftMaterial, start?: number, sweep?: number) {
    sleeve(shaftGroup, material, 7.5, 9, to - from, [0, (from + to) / 2, 0], start, sweep).renderOrder = 2;
  }
  let tubeFrom = 3;
  for (const feed of [lowerFeed, sonarFeed, powerFeed]) {
    // The red marking in the flyer replaces a section of the finish, with no overlay in X-ray.
    if (production && feed === sonarFeed) {
      const red = trackMat(shaftMaterial.clone());
      red.color.setHex(0xe33330);
      shaftMaterials.push(red);
      tube(tubeFrom, 157);
      tube(157, 317, red);
      tubeFrom = 317;
    }
    tube(tubeFrom, feed - 4);
    tube(feed - 4, feed + 4, shaftMaterial, Math.PI + 0.5, 2 * Math.PI - 1);
    tubeFrom = feed + 4;
    sleeve(shaftGroup, rubberTipMat, 3.2, 4.2, 2, [0, feed, -9]).rotation.x = Math.PI / 2;
  }
  tube(tubeFrom, 1020);

  for (const y of [839, 973]) clamp(shaftGroup, y, 9, -1);
  if (production) {
    for (const y of [153, 803, 989]) sleeve(shaftGroup, accent, 9, 9.7, 5, [0, y, 0]);
    sleeve(shaftGroup, matteDarkClipMat, 9, 9.6, 28, [0, 783, 0]);
    sleeve(shaftGroup, accent, 9, 9.7, 1.6, [0, 765, 0]);
  }

  const tipGroup = new THREE.Group();
  tiltPivot.add(tipGroup);
  const tip = [[0, 0], [9, 0], [13, 5], [13.5, 13], [11, 43], [9, 43], [9, 3], [0, 3]]
    .map(([r, y]) => new THREE.Vector2(mm(r), mm(y)));
  tipGroup.add(new THREE.Mesh(trackGeo(new THREE.LatheGeometry(tip, 28)), rubberTipMat));
  sleeve(tipGroup, anodizedAluminumMat, 9, 11.2, 6, [0, 46, 0]);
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
  if (production) {
    const section = [[14, 100], [18.8, 100], [18.8, 104], [18, 108], [16.5, 119],
      [16, 132], [16.3, 146], [17, 157], [18, 166], [18, 170], [14, 170], [14, 100]];
    grip.add(new THREE.Mesh(trackGeo(new THREE.LatheGeometry(
      section.map(([r, y]) => new THREE.Vector2(mm(r), mm(y))), 40)), handleMaterial));
    sleeve(grip, accent, 14, 17.9, 3, [0, 171.5, 0]);
    sleeve(shaftGroup, accent, 11, 12, 5, [0, 1001, 0]);
    const start = batteryLid.children.length;
    panel(batteryLid, matteDarkClipMat, 32, 86, 0.8, [0, 50, -19.8], [], 14);
    for (const y of [16, 20, 24]) panel(batteryLid, accent, 10, 1.4, 0.35, [0, y, -20.15], [], 0.65);
    trim.push(...batteryLid.children.slice(start));
  } else {
    sleeve(grip, handleMaterial, 14, 17, 73, [0, 136.5, 0]);
  }
  for (const y of production ? [124, 129, 134, 139, 144] : [113, 124, 135, 146, 157, 168]) {
    const ring = new THREE.Mesh(trackGeo(new THREE.TorusGeometry(production ? 0.01625 : 0.017, 0.00065, 6, 32)), matteDarkClipMat);
    ring.rotation.x = Math.PI / 2;
    ring.position.y = mm(y);
    grip.add(ring);
  }
  const cap = new THREE.Group();
  grip.add(cap);
  const guide = [[5.2, 173], [17, 173], [17, 180], [8, 180], [5.2, 173]]
    .map(([r, y]) => new THREE.Vector2(mm(r), mm(y)));
  cap.add(new THREE.Mesh(trackGeo(new THREE.LatheGeometry(guide, 32)), handleMaterial));
  block(cap, matteDarkClipMat, [3.6, 1, 2.2], [0, 180.5, -11.5]);
  registerExplode(cap, [0, 0.036, 0]);
  sleeve(shaftGroup, handleMaterial, 9, 11, 27, [0, 1006.5, 0]);
  registerExplode(grip, [0, 0.072, 0]);

  // Two turn LEDs with provisional colors. The 470 Ω resistors mount on N.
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

  // Two 470 Ohm current-limiting resistors (Yellow-Violet-Brown)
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
    const holes: Array<[number, number, number, number]> = [[1, 862 - boxY, 7.2, 7.2]];
    // Open U-slot lets the USB socket lift out with N without crossing the side wall.
    if (side === 1) {
      panel(boxMainGroup, enclosureMat, 27, 120, 2.5, [31, -22.5, -16],
        [[1, 862 - boxY + 22.5, 7.2, 7.2]]).rotation.y = -Math.PI / 2;
      block(boxMainGroup, enclosureMat, [2.5, 31, 27], [29.75, 67, -16]);
      block(boxMainGroup, enclosureMat, [2.5, 14, 8], [29.75, 44.5, -6.5]);
    } else {
      panel(boxMainGroup, enclosureMat, 27, 165, 2.5, [-28.5, 0, -16], holes).rotation.y = -Math.PI / 2;
    }
    block(boxMainGroup, enclosureMat, [57, 2.5, 27], [0, side * 81.25, -16]);
  }

  // Tapered end fairings blend the service case into the smaller tube.
  if (production) {
    for (const side of [-1, 1]) {
      const outline = new THREE.Shape();
      outline.moveTo(-0.029, 0);
      outline.bezierCurveTo(-0.027, 0.013, -0.012, 0.016, 0, 0.016);
      outline.bezierCurveTo(0.012, 0.016, 0.027, 0.013, 0.029, 0);
      outline.closePath();
      const fairing = new THREE.ExtrudeGeometry(outline, { depth: 0.027, bevelEnabled: false, curveSegments: 8 });
      const coords = fairing.getAttribute('position');
      for (let i = 0; i < coords.count; i++) {
        const t = coords.getY(i) / 0.016;
        coords.setZ(i, (coords.getZ(i) - 0.027) * (1 - 0.88 * t) - 0.0025);
      }
      fairing.computeVertexNormals();
      const end = new THREE.Mesh(trackGeo(fairing), enclosureMat);
      end.position.y = side * 0.0825;
      if (side < 0) end.rotation.z = Math.PI;
      boxMainGroup.add(end);
    }
  }

  // Internal reinforcement sits on the tube side of the case.
  block(boxMainGroup, anodizedAluminumMat, [13, 79, 2.5], [0, 0, -5.3]);
  for (const y of [-27, 27]) {
    sleeve(boxMainGroup, chromeMat, 1.1, 3.1, 1, [0, y, -7.05]).rotation.x = Math.PI / 2;
  }

  const boxCoverGroup = new THREE.Group();
  boxCoverGroup.position.set(0, mm(boxY), -0.049);
  tiltPivot.add(boxCoverGroup);
  panel(boxCoverGroup, coverMaterial, 62, 165, 2.5, [0, 0, 0], [], 3).renderOrder = 4;
  for (const x of [-26, 26]) for (const y of [-76, 76]) {
    if (!production) sleeve(boxCoverGroup, chromeMat, 0, 1.65, 0.8, [x, y, -0.4]).rotation.x = Math.PI / 2;
  }
  if (production) {
    // Satin bezel, inset face and tactile radio mark on the outside of the service lid.
    panel(boxCoverGroup, anodizedAluminumMat, 60, 163, 0.7, [0, 0, -0.7], [], 8);
    panel(boxCoverGroup, coverMaterial, 58, 161, 1.6, [0, 0, -2.3], [], 7);
    panel(boxCoverGroup, accent, 36, 3, 0.4, [0, -64, -2.7], [], 1.5);
    for (const r of [8, 12, 16]) {
      const arc = new THREE.Mesh(trackGeo(new THREE.TorusGeometry(mm(r), 0.00085, 6, 32, Math.PI)), accent);
      arc.position.set(0, 0.032, -0.0025);
      boxCoverGroup.add(arc);
    }
    sleeve(boxCoverGroup, chromeMat, 0, 3.6, 0.6, [0, 32, -2.6]).rotation.x = Math.PI / 2;
    for (const x of [-12, -6, 0, 6, 12]) {
      panel(boxCoverGroup, matteDarkClipMat, 2, 21, 0.3, [x, -27, -2.6], [], 1);
    }
  }
  if (production) trim.push(...boxCoverGroup.children.slice(1));
  registerExplode(boxCoverGroup, [-0.163, 0, -0.16]);

  const logicBoard = new THREE.Group();
  const powerBoard = new THREE.Group();
  boxMainGroup.name = 'enclosure';
  boxCoverGroup.name = 'lid';
  const carrierMat = trackMat(new THREE.MeshStandardMaterial({ color: 0x155e63, roughness: 0.54 }));
  for (const [board, y] of [[logicBoard, 940.5], [powerBoard, 864.5]] as const) {
    board.name = board === logicBoard ? 'N' : 'M';
    board.position.set(0, mm(y), -0.0255);
    tiltPivot.add(board);
    const carrier = block(board, carrierMat, [40, 60, 1.6], [0, 0, 0]);
    tagClickable(carrier, board === logicBoard ? 'arduino-nano' : 'power-board', interactables);
    for (const x of [-17, 17]) for (const dy of [-27, 27]) {
      sleeve(boxMainGroup, chromeMat, 1.45, 2.3, 5, [x, y - boxY + dy, -5]).rotation.x = Math.PI / 2;
      block(board, chromeMat, [3, 3, 0.6], [x, dy, -1.05]);
    }
  }
  registerExplode(logicBoard, [-0.066, 0.020, -0.088], true);
  registerExplode(powerBoard, [-0.066, -0.020, -0.088], true);
  powerBoard.add(driverGroup);
  driverGroup.position.set(0.010, 0.001, -0.005);
  driverGroup.rotation.y = Math.PI;
  for (const [resistor, x] of [[r470Left, -5], [r470Right, 5]] as const) {
    resistor.position.set(mm(x), -0.015, -0.0025);
    logicBoard.add(resistor);
  }
  for (const x of [-5, 5]) block(driverGroup, chromeMat, [1.5, 14, 4.1], [x, -11, -2.1]);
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
  batteryGroup.position.y = 0.050;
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
  const cellTermGeo = trackGeo(new THREE.CylinderGeometry(0.0055, 0.0065, 0.0005, 16));
  const posTerm = new THREE.Mesh(cellTermGeo, chromeMat);
  posTerm.position.y = 0.03275;
  batteryGroup.add(posTerm);

  const chargeSocket = new THREE.Group();
  chargeSocket.name = 'USB-C';
  if (production) grip.add(chargeSocket);
  for (const side of [-1, 1]) {
    block(chargeSocket, chromeMat, [9, 5, 0.6], [0, 174, side * 1.45]);
    block(chargeSocket, chromeMat, [0.6, 5, 2.3], [side * 4.3, 174, 0]);
  }
  block(chargeSocket, darkIcMat, [8, 0.8, 2.3], [0, 171.1, 0]);
  block(grip, darkIcMat, [2.6, 12, 9], [18.8, 19, 0]);
  block(grip, chromeMat, [6, 2.4, 2.4], [21.3, 20, 0]).rotation.z = 0.30;
  if (production) tagClickable(chargeSocket, 'battery-shield', interactables);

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

  // MPU6050 with a marked roll axis on board M.
  const mpuGroup = new THREE.Group();
  mpuGroup.position.set(0.009, 0.012, -0.004);
  powerBoard.add(mpuGroup);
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

  // HC-05 and its RXD divider on board M.
  const hc05Group = new THREE.Group();
  hc05Group.position.set(-0.010, 0.005, -0.004);
  powerBoard.add(hc05Group);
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

  // One 2.2k series resistor and two 2.2k in the lower leg.
  for (const y of [-16, -20, -24]) {
    const resistor = createAxialResistor(geometries, materials, [0xdc2626, 0xdc2626, 0xdc2626], chromeMat);
    resistor.position.set(-0.009, mm(y), -0.0025);
    powerBoard.add(resistor);
  }

  tagClickable(hc05Group, 'hc05-bt', interactables);

  // =========================================================================
  // Eyes-Free phone preview, separate from the cane.
  // =========================================================================
  const phoneAssemblyGroup = new THREE.Group();
  phoneAssemblyGroup.position.set(0.24, 0.74, -0.23);
  phoneAssemblyGroup.rotation.y = Math.PI - 0.38;
  const phonePitch = -THREE.MathUtils.degToRad(8);
  root.add(phoneAssemblyGroup);
  componentGroups['phone-clip'] = phoneAssemblyGroup;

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
    new THREE.MeshBasicMaterial({
      map: textures.phoneTexture,
      toneMapped: false,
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
  for (const x of [-24, 24]) block(sonarGroup, sonarShellMaterial, [2, 24, 19], [x, 0, 7.5]);
  for (const y of [-11, 11]) block(sonarGroup, sonarShellMaterial, [46, 2, 19], [0, y, 7.5]);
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
  if (production) {
    for (const x of [-13, 13]) {
      sleeve(sonarCover, accent, 8, 9.5, 1.1, [x, 0, 19.55]).rotation.x = Math.PI / 2;
    }
  }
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
  const eyeShellGeo = trackGeo(new THREE.CylinderGeometry(0.00785, 0.00785, 0.014, 28));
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
    eyeCan.position.set(ex, 0, 0.010);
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
    const wire = new THREE.Mesh(trackGeo(new THREE.TubeGeometry(curve, points.length * 5, 0.00047, 5)), material);
    parent.add(wire);
    internals.push(wire);
  }

  function contact(parent: THREE.Object3D, at: Point, axis: 1 | 2, side: -1 | 1, count = 4) {
    const center = [...at] as Point;
    center[axis] += side * 1.35;
    const size: Point = [count * 1.32 + 2, 3.8, 3.8];
    size[axis] = 2.7;
    const local = localPoint(parent, center).multiplyScalar(1000).toArray();
    const body = block(parent, darkIcMat, size, local);
    body.quaternion.copy(parent.getWorldQuaternion(new THREE.Quaternion()).invert());
    internals.push(body);
    body.name = 'Разъем жгута';
    for (let index = 0; index < count; index++) {
      const pin = [...at] as Point;
      pin[0] += (index - (count - 1) / 2) * 1.32;
      internals.push(block(parent, goldPinMat, [0.74, 0.74, 0.74], localPoint(parent, pin).multiplyScalar(1000).toArray()));
    }
  }

  function bundle(parent: THREE.Object3D, colors: number[], route: Point[]) {
    colors.forEach((color, index) => {
      const offset = (index - (colors.length - 1) / 2) * 1.32;
      line(parent, color, route.map(([x, y, z]) => [x + offset, y, z]));
    });
  }

  const gripPlug: Point = [0, 1020, 0];
  const powerPlug: Point = [0, powerFeed, -21.8];
  const sonarPlug: Point = [0, sonarFeed, -21.8];
  const podPlug = worldPoint(sonarGroup, [0, -6, -2.5]);
  const logicPlug: Point = [13, 902.5, -39];
  const ledPlug: Point = [0, 857, -41];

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

  bundle(powerBoard, powerColors, [powerPlug, [-11, powerFeed, -22], [-11, 900, -22],
    [-11, 900, -39], [0, 884, -39]]);
  bundle(powerBoard, sonarColors, [sonarPlug, [0, 830, -39], [0, 846, -39]]);
  bundle(powerBoard, [0xef4444, 0x1e293b, 0xf59e0b, 0xa855f7, 0x22c55e, 0x38bdf8],
    [logicPlug, [13, 888, -39]]);
  bundle(logicBoard, [0xef4444, 0x1e293b, 0xf59e0b, 0xa855f7, 0x22c55e, 0x38bdf8],
    [logicPlug, [13, 912, -39]]);
  for (const [parent, y, x, count] of [[powerBoard, 884, 0, 4], [powerBoard, 846, 0, 4],
    [powerBoard, 888, 13, 6], [logicBoard, 912, 13, 6], [powerBoard, 855, 0, 4]] as const) {
    contact(parent, [x, y, -39], 2, 1, count);
  }

  // Shield pads and motor tabs are local to the handle. The switch carries +5 V.
  const shieldPads: Point = [0, 1054, 11.8];
  const switchPads: Point = [17.5, 1039, 0];
  const motorTabs: Point = [0, 1133, 0];
  contact(batteryGroup, shieldPads, 2, 1, 3);
  contact(grip, switchPads, 1, 1, 2);
  contact(vibroGroup, motorTabs, 1, 1, 2);
  line(grip, powerColors[0], [[-1.98, 1020, 0], [-2, 1024, -13], [10, 1026, -13],
    [16, 1032, -5], [16.84, 1039, 0]]);
  line(grip, powerColors[0], [[18.16, 1039, 0], [16, 1049, 15], [0, 1053, 15], [-1.32, 1054, 11.8]]);
  line(grip, powerColors[0], [[18.16, 1039, 0], [15.5, 1052, -12], [11.5, 1122, -6], [-0.66, 1133, 0]]);
  line(grip, powerColors[1], [[-0.66, 1020, 0], [-0.66, 1020, 15], [0, 1054, 11.8]]);
  line(grip, powerColors[2], [[0.66, 1020, 0], [0.66, 1020, 16], [1.32, 1054, 11.8]]);
  line(grip, powerColors[3], [[1.98, 1020, 0], [12, 1028, -12], [10, 1123, -7], [0.66, 1133, 0]]);
  if (production) {
    contact(chargeSocket, [0, 1191, 0], 1, 1, 2);
    line(grip, powerColors[0], [[-0.66, 1191, 0], [-9, 1180, 4], [-9, 1131, 5], [-10, 1116, 11.8]]);
    line(grip, powerColors[1], [[0.66, 1191, 0], [-8, 1180, 5], [-8, 1131, 6], [-8.68, 1116, 11.8]]);
    contact(batteryGroup, [-9.34, 1116, 11.8], 2, 1, 2);
  }
  for (const side of [-1, 1]) {
    const signalColor = side === -1 ? 0x22c55e : 0xf59e0b;
    const signalPin = side === -1 ? -1.98 : 0.66;
    line(turnLedsGroup, signalColor, [[signalPin, 857, -41], [side * 10, 856, -40],
      [side * 19, 860, -40], [side * 29.8, 862, -31]]);
    line(turnLedsGroup, 0x1e293b, [[signalPin + 1.32, 857, -41], [side * 10, 858, -42],
      [side * 19, 861, -42], [side * 29.8, 862, -33]]);
    block(turnLedsGroup, goldPinMat, [1.8, 0.8, 0.8], [side * 29.6, 0, 1]);
    block(turnLedsGroup, goldPinMat, [1.8, 0.8, 0.8], [side * 29.6, 0, -1]);
  }
  bundle(powerBoard, [0x22c55e, 0x1e293b, 0xf59e0b, 0x1e293b],
    [ledPlug, [0, 855, -39]]);

  internals.push(logicBoard, powerBoard, batteryGroup, vibroGroup, sonarPcb);
  // Batch rigid siblings only. Never fold selectable components, rotor or wave effects
  // into their parents. Visibility of wiring and trim stays independent of the shells.
  for (const parent of [shaftGroup, boxMainGroup, boxCoverGroup, grip, cap, batteryLid,
    chargeSocket, logicBoard, powerBoard, batteryGroup, turnLedsGroup, sonarGroup]) {
    const batches = new Map<string, THREE.Mesh[]>();
    for (const child of parent.children) {
      if (!(child instanceof THREE.Mesh) || child instanceof THREE.InstancedMesh ||
          child.userData.componentId || child.children.length || !child.visible ||
          sonarWaves.some(wave => wave.mesh === child)) continue;
      const key = [child.material.uuid, child.renderOrder, internals.includes(child), trim.includes(child)].join('/');
      const group = batches.get(key) ?? [];
      group.push(child);
      batches.set(key, group);
    }
    for (const group of batches.values()) {
      if (group.length < 2) continue;
      const first = group[0];
      const indexed = group.every(m => m.geometry.index);
      const pieces = group.map(m => {
        m.updateMatrix();
        const geometry = !indexed && m.geometry.index ? m.geometry.toNonIndexed() : m.geometry.clone();
        return geometry.applyMatrix4(m.matrix);
      });
      const merged = mergeGeometries(pieces);
      pieces.forEach(piece => piece.dispose());
      if (!merged) continue;
      const batch = new THREE.Mesh(trackGeo(merged), first.material);
      batch.renderOrder = first.renderOrder;
      parent.remove(...group);
      parent.add(batch);
      for (const list of [internals, trim]) {
        if (!list.includes(first)) continue;
        for (const part of group) list.splice(list.indexOf(part), 1);
        list.push(batch);
      }
    }
  }

  for (const body of [boxMainGroup, boxCoverGroup, grip, batteryLid, cap]) {
    for (const mesh of body.children) {
      if (mesh instanceof THREE.Mesh && !internals.includes(mesh)) {
        mesh.userData.componentId = body === boxMainGroup || body === boxCoverGroup ? 'power-board' : 'battery-shield';
      }
    }
  }
  return {
    trim,
    shadow,
    internals,
    root,
    tiltPivot,
    explodableParts,
    assembledPickTargets: [...new Set([
      ...interactables.filter((item) => ['turn-leds', 'sonar-module', 'phone-clip'].includes(item.userData.componentId)),
      ...boxMainGroup.children,
      ...boxCoverGroup.children,
      ...grip.children.filter((child) => child.userData.componentId),
      ...batteryLid.children,
      ...cap.children,
    ])],
    shellMaterials: [enclosureMat],
    coverMaterial,
    shaftMaterials,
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
      nanoPins.dispose();
      mpuPins.dispose();
      geometries.forEach((g) => g.dispose());
      materials.forEach((m) => m.dispose());
    },
  };
}
