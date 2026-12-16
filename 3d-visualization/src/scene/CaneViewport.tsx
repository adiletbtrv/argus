import { useEffect, useRef, useState } from 'react';
import * as THREE from 'three';
import { OrbitControls } from 'three/addons/controls/OrbitControls.js';
import { RoomEnvironment } from 'three/addons/environments/RoomEnvironment.js';
import {
  COMPONENT_BY_ID,
  DEFAULT_CAMERA,
  MOBILE_DEFAULT_CAMERA,
  type ComponentId,
} from '../data/components';
import {
  type CaneSimulation,
  getViewModeTargets,
  type ViewMode,
} from '../sim/telemetry';
import { buildArgusCane, poseAssembly } from './caneBuilder';
import { createProceduralTextures } from './textures';

export interface CaneViewportProps {
  production: boolean;
  viewMode: ViewMode;
  selectedId: ComponentId | null;
  simulation: CaneSimulation;
  workingGrip: boolean;
  resetCameraToken: number;
  mobileSheetOpen: boolean;
  onSelectComponent: (id: ComponentId | null) => void;
}

const _camTargetPos = new THREE.Vector3();
const _camTargetLook = new THREE.Vector3();
const _mouseNdc = new THREE.Vector2();
const _raycaster = new THREE.Raycaster();
const _highlightColor = new THREE.Color(0x2563eb);
const _hoverColor = new THREE.Color(0x38bdf8);
const _blackColor = new THREE.Color(0x000000);

function detectSoftwareGl(): boolean {
  try {
    const canvas = document.createElement('canvas');
    const gl = canvas.getContext('webgl2') || canvas.getContext('webgl');
    if (!gl) return true;
    const ext = gl.getExtension('WEBGL_debug_renderer_info');
    const param = ext ? ext.UNMASKED_RENDERER_WEBGL : gl.RENDERER;
    const gpu = String(gl.getParameter(param) ?? '');
    gl.getExtension('WEBGL_lose_context')?.loseContext();
    return /SwiftShader|llvmpipe|softpipe|Software|Basic Render/i.test(gpu);
  } catch {
    return true;
  }
}

export function CaneViewport({
  production,
  viewMode,
  selectedId,
  simulation,
  workingGrip,
  resetCameraToken,
  mobileSheetOpen,
  onSelectComponent,
}: CaneViewportProps) {
  const mountRef = useRef<HTMLDivElement | null>(null);
  const statsRef = useRef<HTMLSpanElement>(null);
  const [contextLost, setContextLost] = useState(false);

  const stateRef = useRef({
    production,
    viewMode,
    selectedId,
    simulation,
    workingGrip,
    mobileSheetOpen,
    onSelectComponent,
  });

  stateRef.current = {
    production,
    viewMode,
    selectedId,
    simulation,
    workingGrip,
    mobileSheetOpen,
    onSelectComponent,
  };

  // Trigger camera transition whenever selection, mode, or reset token changes
  const cameraRequestRef = useRef<{
    active: boolean;
    position: [number, number, number];
    target: [number, number, number];
  }>({
    active: false,
    position: DEFAULT_CAMERA.position,
    target: DEFAULT_CAMERA.target,
  });

  const wakeRenderRef = useRef<(() => void) | null>(null);

  const getResponsiveDefaultCamera = () => {
    const isPortrait = typeof window !== 'undefined' && window.innerWidth < 768;
    return isPortrait ? MOBILE_DEFAULT_CAMERA : DEFAULT_CAMERA;
  };

  useEffect(() => {
    if (selectedId) {
      const comp = COMPONENT_BY_ID[selectedId];
      const preset = viewMode === 'exploded' ? comp.explodedCamera : comp.camera;
      cameraRequestRef.current = {
        active: true,
        position: preset.position,
        target: preset.target,
      };
    } else {
      const def = getResponsiveDefaultCamera();
      cameraRequestRef.current = {
        active: true,
        position: def.position,
        target: def.target,
      };
    }
    wakeRenderRef.current?.();
  }, [selectedId, viewMode, resetCameraToken, workingGrip, mobileSheetOpen, simulation.angleDeg]);

  useEffect(() => {
    wakeRenderRef.current?.();
  }, [simulation, mobileSheetOpen, production]);

  useEffect(() => {
    const container = mountRef.current;
    if (!container) return;

    const isSoftwareGl = detectSoftwareGl();

    let renderer: THREE.WebGLRenderer;
    try {
      renderer = new THREE.WebGLRenderer({
        antialias: true,
        powerPreference: 'high-performance',
        alpha: true,
      });
    } catch {
      setContextLost(true);
      return;
    }

    renderer.outputColorSpace = THREE.SRGBColorSpace;
    renderer.toneMapping = THREE.ACESFilmicToneMapping;
    renderer.toneMappingExposure = 1.06;
    const maxRatio = isSoftwareGl ? 1 : Math.min(window.devicePixelRatio || 1, 1.75);
    const pixelBudget = () => Math.min(maxRatio,
      Math.sqrt(2_000_000 / Math.max(1, container.clientWidth * container.clientHeight)));
    renderer.setPixelRatio(pixelBudget());
    renderer.shadowMap.enabled = false;
    renderer.domElement.style.display = 'block';
    renderer.domElement.style.width = '100%';
    renderer.domElement.style.height = '100%';
    renderer.domElement.style.touchAction = 'none';
    container.appendChild(renderer.domElement);

    const scene = new THREE.Scene();
    renderer.domElement.style.background = "radial-gradient(ellipse at 45% 37%, #fff, #e7eef5 85%, #dae5f0)";
    scene.fog = new THREE.Fog(0xf8fafc, 3.8, 9.2);

    const width = Math.max(container.clientWidth, 1);
    const height = Math.max(container.clientHeight, 1);
    renderer.setSize(width, height, false);

    const initialDef = width < 768 ? MOBILE_DEFAULT_CAMERA : DEFAULT_CAMERA;
    const camera = new THREE.PerspectiveCamera(40, width / height, 0.04, 24);
    camera.position.set(...initialDef.position);

    const controls = new OrbitControls(camera, renderer.domElement);
    controls.target.set(...initialDef.target);
    controls.enableDamping = !isSoftwareGl;
    controls.dampingFactor = 0.075;
    controls.enablePan = true;
    controls.panSpeed = 0.7;
    controls.rotateSpeed = 0.78;
    controls.zoomSpeed = 0.85;
    controls.minDistance = 0.105;
    controls.maxDistance = 3.2;
    controls.maxPolarAngle = Math.PI * 0.94;
    controls.minPolarAngle = 0.08;
    controls.touches = {
      ONE: THREE.TOUCH.ROTATE,
      TWO: THREE.TOUCH.DOLLY_PAN,
    };
    controls.update();

    const pmremGenerator = new THREE.PMREMGenerator(renderer);
    const roomEnv = new RoomEnvironment();
    const envTarget = pmremGenerator.fromScene(roomEnv, 0.04, 0.1, 100, { size: 64 });
    scene.environment = envTarget.texture;
    roomEnv.dispose();
    pmremGenerator.dispose();

    const hemiLight = new THREE.HemisphereLight(0xf1f5ff, 0xe2e8f0, 0.92);
    scene.add(hemiLight);

    const keyLight = new THREE.DirectionalLight(0xfff7ed, 1.32);
    keyLight.position.set(2.2, 3.4, 2.5);
    scene.add(keyLight);

    const rimLight = new THREE.DirectionalLight(0xdbeafe, 0.78);
    rimLight.position.set(-2.3, 1.9, -2.1);
    scene.add(rimLight);

    const maxAnisotropy = Math.min(renderer.capabilities.getMaxAnisotropy(), 8);
    const textures = createProceduralTextures(maxAnisotropy);
    let series = stateRef.current.production;
    let rig = buildArgusCane(textures, series);
    scene.add(rig.root);

    // Keep the presentation angle independent of the simulated IMU and the phone.
    const midpoint = new THREE.Vector3(0, 0.6, 0);
    let roll = 0;
    const studioAngle = () => THREE.MathUtils.clamp((camera.aspect - 0.52) * 1.18 + 0.16, 0.12, 1.06);
    roll = studioAngle();
    let showingInterior: boolean | undefined;

    // --- Interactive Pointer Picking (Click & Throttled Hover) ---
    let hoveredId: ComponentId | null = null;
    let pointerDownX = 0;
    let pointerDownY = 0;
    let lastHoverCheck = 0;

    const pickComponent = (clientX: number, clientY: number): ComponentId | null => {
      const rect = renderer.domElement.getBoundingClientRect();
      if (rect.width <= 0 || rect.height <= 0) return null;
      _mouseNdc.x = ((clientX - rect.left) / rect.width) * 2 - 1;
      _mouseNdc.y = -((clientY - rect.top) / rect.height) * 2 + 1;
      _raycaster.setFromCamera(_mouseNdc, camera);
      const hits = _raycaster.intersectObjects(
        stateRef.current.viewMode === 'assembled' ? rig.assembledPickTargets : rig.interactables, false,
      );
      for (const hit of hits) {
        let node: THREE.Object3D | null = hit.object;
        while (node && node.visible) node = node.parent;
        if (!node) return hit.object.userData.componentId ?? null;
      }
      return null;
    };

    const onPointerDown = (e: PointerEvent) => {
      pointerDownX = e.clientX;
      pointerDownY = e.clientY;
    };

    const onPointerUp = (e: PointerEvent) => {
      const dx = e.clientX - pointerDownX;
      const dy = e.clientY - pointerDownY;
      if (dx * dx + dy * dy > 36) return; // Ignore orbit drag
      const hitId = pickComponent(e.clientX, e.clientY);
      if (hitId) {
        stateRef.current.onSelectComponent(hitId);
      }
    };

    const onPointerMove = (e: PointerEvent) => {
      if (e.pointerType !== 'mouse') return;
      const now = performance.now();
      if (now - lastHoverCheck < 50) return;
      lastHoverCheck = now;
      const hitId = pickComponent(e.clientX, e.clientY);
      if (hitId !== hoveredId) {
        hoveredId = hitId;
        renderer.domElement.style.cursor = hitId ? 'pointer' : 'grab';
        wakeRenderRef.current?.();
      }
    };

    let manualOrbit = false;
    const onControlsStart = () => {
      manualOrbit = true;
      // User manual orbit always takes priority over scripted camera focus
      cameraRequestRef.current.active = false;
    };

    const onControlsChange = () => {
      requestRender();
    };

    const onContextLost = (e: Event) => {
      e.preventDefault();
      setContextLost(true);
    };

    const onContextRestored = () => {
      setContextLost(false);
      wakeRenderRef.current?.();
    };

    renderer.domElement.addEventListener('pointerdown', onPointerDown);
    renderer.domElement.addEventListener('pointerup', onPointerUp);
    renderer.domElement.addEventListener('pointermove', onPointerMove);
    renderer.domElement.addEventListener('webglcontextlost', onContextLost);
    renderer.domElement.addEventListener('webglcontextrestored', onContextRestored);
    controls.addEventListener('start', onControlsStart);
    controls.addEventListener('change', onControlsChange);

    // --- Resize Observer ---
    const onResize = () => {
      const w = Math.max(container.clientWidth, 1);
      const h = Math.max(container.clientHeight, 1);
      camera.aspect = w / h;
      camera.updateProjectionMatrix();
      renderer.setPixelRatio(pixelBudget());
      renderer.setSize(w, h, false);
      if (!stateRef.current.selectedId) {
        const def = w < 768 ? MOBILE_DEFAULT_CAMERA : DEFAULT_CAMERA;
        cameraRequestRef.current = {
          active: true,
          position: def.position,
          target: def.target,
        };
      }
      requestRender();
    };
    const resizeObserver = new ResizeObserver(onResize);
    resizeObserver.observe(container);

    const initialTargets = getViewModeTargets(stateRef.current.viewMode);
    let currentExplode = initialTargets.explodeTarget;
    let currentXray = initialTargets.xrayTarget;
    let currentTiltZ = 0;
    let currentPitch = 0;
    let elapsedSec = 0;
    let lastTimeMs = performance.now();
    let frameId = 0;
    let disposed = false;
    let lastAnchorId: ComponentId | null = null;
    const anchor = new THREE.Vector3();
    const anchorDelta = new THREE.Vector3();
    const previousAnchor = new THREE.Vector3();
    let projectionShift = 0;
    let lastMotorPulseAt = -Infinity;

    const updateSceneStep = (dt: number): boolean => {
      const { viewMode: mode, selectedId: selId, simulation, workingGrip } = stateRef.current;
      if (series !== stateRef.current.production) {
        scene.remove(rig.root);
        rig.dispose();
        series = stateRef.current.production;
        rig = buildArgusCane(textures, series);
        scene.add(rig.root);
        showingInterior = undefined;
        hoveredId = null;
      }
      const targets = getViewModeTargets(mode);
      const pitch = workingGrip ? Math.PI / 4 : 0;
      const tiltRad = THREE.MathUtils.degToRad(simulation.angleDeg);
      const phone = rig.componentGroups['phone-clip'];
      phone.visible = selId === 'phone-clip' || (mode === 'exploded' && !selId && camera.aspect > 1);
      if (phone.visible) textures.updatePhoneScreen(simulation.packet);
      const obstacle = simulation.distanceCm > 0 && simulation.distanceCm < 60;
      const motorVisible = simulation.d9 || simulation.motorPulseAt > lastMotorPulseAt ||
        (!simulation.chargingPulse && performance.now() - simulation.motorPulseAt < 120);
      lastMotorPulseAt = simulation.motorPulseAt;

      const dampFactor = isSoftwareGl ? 14 : 7.5;
      currentExplode = THREE.MathUtils.damp(currentExplode, targets.explodeTarget, dampFactor, dt);
      currentXray = THREE.MathUtils.damp(currentXray, targets.xrayTarget, dampFactor, dt);
      currentTiltZ = THREE.MathUtils.damp(currentTiltZ, -tiltRad, dampFactor, dt);

      // Snap close values so software WebGL can settle cleanly
      if (Math.abs(currentExplode - targets.explodeTarget) < 0.002) currentExplode = targets.explodeTarget;
      if (Math.abs(currentXray - targets.xrayTarget) < 0.002) currentXray = targets.xrayTarget;
      if (Math.abs(currentTiltZ + tiltRad) < 0.002) currentTiltZ = -tiltRad;

      // Apply smooth cane tilt around bottom ferrule pivot (y = 0)
      currentPitch = THREE.MathUtils.damp(currentPitch, pitch, dampFactor, dt);
      if (Math.abs(pitch - currentPitch) < 0.002) currentPitch = pitch;
      const rollTarget = selId || workingGrip || Math.abs(tiltRad) > 0.01 ? 0 : studioAngle();
      roll = THREE.MathUtils.damp(roll, rollTarget, dampFactor, dt);
      if (Math.abs(roll - rollTarget) < 0.002) roll = rollTarget;
      rig.tiltPivot.rotation.set(currentPitch, 0, currentTiltZ + roll, 'XYZ');
      // Frame the midpoint at rest. Working grip keeps the tip on the ground.
      rig.tiltPivot.position.copy(midpoint).applyQuaternion(rig.tiltPivot.quaternion)
        .sub(midpoint).multiplyScalar(workingGrip ? 0 : -1);
      const reveal = currentExplode > 0 || currentXray > 0;
      if (reveal !== showingInterior) {
        for (const item of rig.internals) item.visible = reveal;
        showingInterior = reveal;
      }

      poseAssembly(rig.explodableParts, currentExplode);
      for (const item of rig.trim) item.visible = mode !== 'xray';
      rig.shadow.visible = !manualOrbit && !selId && !workingGrip && !reveal && Math.abs(tiltRad) < 0.01;

      // Apply X-Ray translucency to outer shells, tube, handle, and sonar pod
      const shellOpacity = 1 - currentXray * 0.78;
      const coverOpacity = 1 - currentXray * 0.84;
      const shaftOpacity = 1 - currentXray * 0.74;
      const handleOpacity = 1 - currentXray * 0.72;
      const sonarShellOpacity = 1 - currentXray * 0.65;

      for (let i = 0; i < rig.shellMaterials.length; i++) {
        const m = rig.shellMaterials[i];
        m.opacity = shellOpacity;
        m.depthWrite = shellOpacity > 0.92;
      }
      rig.coverMaterial.opacity = coverOpacity;
      rig.coverMaterial.depthWrite = coverOpacity > 0.92;

      rig.shaftMaterial.opacity = shaftOpacity;
      rig.shaftMaterial.depthWrite = shaftOpacity > 0.92;

      rig.handleMaterial.opacity = handleOpacity;
      rig.handleMaterial.depthWrite = handleOpacity > 0.92;

      rig.sonarShellMaterial.opacity = sonarShellOpacity;
      rig.sonarShellMaterial.depthWrite = sonarShellOpacity > 0.92;

      const leftActive = simulation.activeLed === 'left';
      const rightActive = simulation.activeLed === 'right';
      rig.leftLedMat.emissiveIntensity = leftActive ? 2.4 : 0.06;
      rig.rightLedMat.emissiveIntensity = rightActive ? 2.4 : 0.06;
      rig.leftHalo.visible = leftActive;
      rig.rightHalo.visible = rightActive;
      (rig.leftHalo.material as THREE.SpriteMaterial).opacity = leftActive ? 0.78 : 0;
      (rig.rightHalo.material as THREE.SpriteMaterial).opacity = rightActive ? 0.78 : 0;

      if (motorVisible) {
        rig.motorRotor.rotateY(dt * 68);
      }

      // Concentric ultrasonic wave rings emitted from lower sonar when obstacle < 60 cm
      for (let i = 0; i < rig.sonarWaves.length; i++) {
        const wave = rig.sonarWaves[i];
        if (obstacle) {
          wave.mesh.visible = true;
          const progress = (elapsedSec * (1.1 + (60 - simulation.distanceCm) / 60) * 0.65 + wave.phaseOffset) % 1;
          wave.mesh.position.z = 0.028 + progress * 0.34;
          const scale = 0.75 + progress * 3.4;
          wave.mesh.scale.set(scale, scale, 1);
          const fade = Math.sin(progress * Math.PI);
          wave.material.opacity = fade * 0.42;
          wave.material.color.setHex(simulation.sonarPauseMs > 0 ? 0xef4444 : 0x0ea5e9);
        } else {
          wave.mesh.visible = false;
          wave.material.opacity = 0;
        }
      }

      // Apply subtle selection / hover highlight
      const compIds = Object.keys(rig.highlightMaterials) as ComponentId[];
      for (let i = 0; i < compIds.length; i++) {
        const id = compIds[i];
        if (id === 'turn-leds') continue; // LEDs manage their own active emissive
        const mats = rig.highlightMaterials[id];
        const isSel = selId === id;
        const isHov = hoveredId === id && !isSel;
        for (let j = 0; j < mats.length; j++) {
          const mat = mats[j];
          if (isSel) {
            mat.emissive.copy(_highlightColor);
            mat.emissiveIntensity = 0.28;
          } else if (isHov) {
            mat.emissive.copy(_hoverColor);
            mat.emissiveIntensity = 0.16;
          } else {
            mat.emissive.copy(_blackColor);
            mat.emissiveIntensity = 0;
          }
        }
      }

      const width = renderer.domElement.clientWidth;
      const height = renderer.domElement.clientHeight;
      const shift = width < 768 && selId && stateRef.current.mobileSheetOpen ? 0.28 : 0;
      if (shift !== projectionShift || (shift && camera.view?.fullWidth !== width) ||
        (shift && camera.view?.fullHeight !== height)) {
        projectionShift = shift;
        if (shift && width && height) camera.setViewOffset(width, height, 0, height * shift, width, height);
        else camera.clearViewOffset();
      }

      if (selId) {
        rig.componentGroups[selId].getWorldPosition(anchor);
        if (lastAnchorId === selId && !cameraRequestRef.current.active) {
          anchorDelta.subVectors(anchor, previousAnchor);
          camera.position.add(anchorDelta);
          controls.target.add(anchorDelta);
        }
        previousAnchor.copy(anchor);
      }
      lastAnchorId = selId;

      // Smooth scripted camera transition on component click / mode change / reset
      let camMoving = false;
      if (cameraRequestRef.current.active) {
        manualOrbit = false;
        _camTargetPos.set(...cameraRequestRef.current.position);
        _camTargetLook.set(...cameraRequestRef.current.target);
        if (selId) {
          const focusScale = selId === 'phone-clip' ? 1 : selId === 'battery-shield' ? 0.65 : 0.48;
          _camTargetPos.sub(_camTargetLook).multiplyScalar(focusScale * (shift ? 1.7 : 1)).add(anchor);
          _camTargetLook.copy(anchor);
        } else if (workingGrip) {
          _camTargetLook.set(0, 0.44, 0.40);
          _camTargetPos.set(1.38, 0.91, -0.95);
          if (camera.aspect < 1) _camTargetPos.set(0.55, 0.8, -1.75);
        } else {
          const angle = Math.abs(tiltRad) > 0.01 ? -tiltRad : studioAngle();
          const margin = mode === 'exploded' ? 1.20 : 1;
          const fit = Math.max(1.22, 2.11 * Math.abs(Math.cos(angle)),
            (2.1 * Math.abs(Math.sin(angle)) + 0.18) / camera.aspect);
          _camTargetPos.sub(_camTargetLook).setLength(fit * margin).add(_camTargetLook);
        }

        const camDamp = isSoftwareGl ? 16 : 6.2;
        camera.position.x = THREE.MathUtils.damp(camera.position.x, _camTargetPos.x, camDamp, dt);
        camera.position.y = THREE.MathUtils.damp(camera.position.y, _camTargetPos.y, camDamp, dt);
        camera.position.z = THREE.MathUtils.damp(camera.position.z, _camTargetPos.z, camDamp, dt);

        controls.target.x = THREE.MathUtils.damp(controls.target.x, _camTargetLook.x, camDamp, dt);
        controls.target.y = THREE.MathUtils.damp(controls.target.y, _camTargetLook.y, camDamp, dt);
        controls.target.z = THREE.MathUtils.damp(controls.target.z, _camTargetLook.z, camDamp, dt);

        const posDistSq = camera.position.distanceToSquared(_camTargetPos);
        const lookDistSq = controls.target.distanceToSquared(_camTargetLook);
        if (posDistSq < 0.0001 && lookDistSq < 0.0001) {
          camera.position.copy(_camTargetPos);
          controls.target.copy(_camTargetLook);
          cameraRequestRef.current.active = false;
        } else {
          camMoving = true;
        }
      }

      controls.update();

      const transitionsActive =
        camMoving || roll !== rollTarget || currentPitch !== pitch ||
        Math.abs(currentExplode - targets.explodeTarget) > 0.002 ||
        Math.abs(currentXray - targets.xrayTarget) > 0.002 ||
        Math.abs(currentTiltZ + tiltRad) > 0.002;

      return transitionsActive || obstacle || (motorVisible && reveal);
    };

    // One scheduler for drag, damping, telemetry, and scripted transitions.
    // Static views consume no animation frames. Ignore idle gaps in the DPR controller.
    const stats = statsRef.current;
    const toggleStats = (event: KeyboardEvent) => {
      if (stats && event.code === 'KeyF' && !event.repeat && !event.altKey && !event.ctrlKey && !event.metaKey) {
        stats.hidden = !stats.hidden;
      }
    };
    window.addEventListener('keydown', toggleStats);
    let continuous = false;
    let samples = 0;
    let sampleTime = 0;
    function requestRender() {
      if (!disposed && !frameId && !document.hidden && !renderer.getContext().isContextLost()) {
        frameId = requestAnimationFrame(draw);
      }
    }
    function draw(now: number) {
      frameId = 0;
      const elapsed = now - lastTimeMs;
      lastTimeMs = now;
      if (continuous && elapsed > 0 && !document.hidden) {
        sampleTime += elapsed;
        if (++samples === 30) {
          const mean = sampleTime / samples;
          const ratio = renderer.getPixelRatio();
          if (stats && !stats.hidden) {
            stats.textContent = `${Math.round(1000 / mean)} FPS / ${renderer.info.render.calls} calls`;
          }
          const next = mean > 19 ? Math.max(0.72, ratio * 0.83) : mean < 17 ? ratio + 0.1 : ratio;
          const limited = Math.min(pixelBudget(), next);
          if (Math.abs(limited - ratio) > 0.04) renderer.setPixelRatio(limited);
          sampleTime = samples = 0;
        }
      } else {
        samples = sampleTime = 0;
      }
      const dt = THREE.MathUtils.clamp(elapsed / 1000, 0.001, 0.08);
      elapsedSec += dt;
      const active = updateSceneStep(dt);
      renderer.render(scene, camera);
      if (active) requestRender();
      continuous = frameId !== 0;
    }
    wakeRenderRef.current = requestRender;
    document.addEventListener('visibilitychange', requestRender);
    requestRender();

    return () => {
      disposed = true;
      wakeRenderRef.current = null;
      cancelAnimationFrame(frameId);
      window.removeEventListener('keydown', toggleStats);
      document.removeEventListener('visibilitychange', requestRender);
      resizeObserver.disconnect();
      renderer.domElement.removeEventListener('pointerdown', onPointerDown);
      renderer.domElement.removeEventListener('pointerup', onPointerUp);
      renderer.domElement.removeEventListener('pointermove', onPointerMove);
      renderer.domElement.removeEventListener('webglcontextlost', onContextLost);
      renderer.domElement.removeEventListener('webglcontextrestored', onContextRestored);
      controls.removeEventListener('start', onControlsStart);
      controls.removeEventListener('change', onControlsChange);
      controls.dispose();
      rig.dispose();
      textures.dispose();
      envTarget.dispose();
      renderer.dispose();
      if (renderer.domElement.parentElement === container) {
        container.removeChild(renderer.domElement);
      }
    };
  }, []);

  return (
    <div className="argus-viewport relative w-full h-full">
      <div
        ref={mountRef}
        className="w-full h-full outline-none"
        aria-label="Интерактивная 3D-модель умной трости Argus Smart Cane"
      />
      <span ref={statsRef} hidden={!new URLSearchParams(location.search).has('perf')}
        className="pointer-events-none absolute right-3 top-16 rounded-md bg-slate-950 px-2 py-1 font-mono text-xs text-white md:left-1/2 md:right-auto md:top-5 md:-translate-x-1/2">
        FPS / 30 кадров
      </span>
      {contextLost && (
        <div className="absolute inset-0 flex items-center justify-center bg-[#F8FAFC] p-6 text-center">
          <div className="max-w-sm rounded-xl border border-slate-200 bg-white p-6 shadow-sm">
            <h2 className="text-base font-semibold text-slate-900">
              WebGL временно недоступен
            </h2>
            <p className="mt-2 text-sm text-slate-600">
              Графический контекст был приостановлен браузером. Обновите страницу для восстановления 3D-сцены.
            </p>
          </div>
        </div>
      )}
    </div>
  );
}
