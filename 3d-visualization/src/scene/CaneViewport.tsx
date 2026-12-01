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
import { buildArgusCane } from './caneBuilder';
import { createProceduralTextures } from './textures';

export interface CaneViewportProps {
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
  viewMode,
  selectedId,
  simulation,
  workingGrip,
  resetCameraToken,
  mobileSheetOpen,
  onSelectComponent,
}: CaneViewportProps) {
  const mountRef = useRef<HTMLDivElement | null>(null);
  const [contextLost, setContextLost] = useState(false);

  const stateRef = useRef({
    viewMode,
    selectedId,
    simulation,
    workingGrip,
    mobileSheetOpen,
    onSelectComponent,
  });

  stateRef.current = {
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
  }, [selectedId, viewMode, resetCameraToken, workingGrip, mobileSheetOpen]);

  useEffect(() => {
    wakeRenderRef.current?.();
  }, [simulation, mobileSheetOpen]);

  useEffect(() => {
    const container = mountRef.current;
    if (!container) return;

    const isSoftwareGl = detectSoftwareGl();

    let renderer: THREE.WebGLRenderer;
    try {
      renderer = new THREE.WebGLRenderer({
        antialias: !isSoftwareGl,
        powerPreference: 'high-performance',
        alpha: false,
      });
    } catch {
      setContextLost(true);
      return;
    }

    renderer.outputColorSpace = THREE.SRGBColorSpace;
    renderer.toneMapping = THREE.ACESFilmicToneMapping;
    renderer.toneMappingExposure = 1.06;
    renderer.setPixelRatio(isSoftwareGl ? 1 : Math.min(window.devicePixelRatio || 1, 1.5));
    renderer.shadowMap.enabled = false;
    renderer.domElement.style.display = 'block';
    renderer.domElement.style.width = '100%';
    renderer.domElement.style.height = '100%';
    renderer.domElement.style.touchAction = 'none';
    container.appendChild(renderer.domElement);

    const scene = new THREE.Scene();
    scene.background = new THREE.Color(0xf8fafc);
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
    controls.minDistance = 0.24;
    controls.maxDistance = 3.2;
    controls.maxPolarAngle = Math.PI * 0.51;
    controls.minPolarAngle = 0.08;
    controls.touches = {
      ONE: THREE.TOUCH.ROTATE,
      TWO: THREE.TOUCH.DOLLY_PAN,
    };
    controls.update();

    const pmremGenerator = new THREE.PMREMGenerator(renderer);
    const roomEnv = new RoomEnvironment();
    const envTarget = pmremGenerator.fromScene(roomEnv, 0.04);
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
    const rig = buildArgusCane(textures);
    scene.add(rig.root);

    const shadowPlaneGeo = new THREE.CircleGeometry(0.32, 32);
    shadowPlaneGeo.rotateX(-Math.PI / 2);
    const shadowPlaneMat = new THREE.MeshBasicMaterial({
      map: textures.contactShadowMap,
      transparent: true,
      opacity: 0.78,
      depthWrite: false,
    });
    const shadowPlane = new THREE.Mesh(shadowPlaneGeo, shadowPlaneMat);
    shadowPlane.position.y = 0.002;
    scene.add(shadowPlane);

    const floorRingGeo = new THREE.RingGeometry(0.34, 0.345, 48);
    floorRingGeo.rotateX(-Math.PI / 2);
    const floorRingMat = new THREE.MeshBasicMaterial({
      color: 0xcbd5e1,
      transparent: true,
      opacity: 0.55,
      depthWrite: false,
    });
    const floorRing = new THREE.Mesh(floorRingGeo, floorRingMat);
    floorRing.position.y = 0.001;
    scene.add(floorRing);

    if (!isSoftwareGl) {
      renderer.compile(scene, camera);
    }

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
      if (hits.length > 0) {
        const compId = hits[0].object.userData.componentId as ComponentId | undefined;
        return compId ?? null;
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

    const onControlsStart = () => {
      // User manual orbit always takes priority over scripted camera focus
      cameraRequestRef.current.active = false;
    };

    const onControlsChange = () => {
      if (isSoftwareGl) {
        requestSoftRender();
      }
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
      renderer.setSize(w, h, false);
      if (!stateRef.current.selectedId) {
        const def = w < 768 ? MOBILE_DEFAULT_CAMERA : DEFAULT_CAMERA;
        cameraRequestRef.current = {
          active: true,
          position: def.position,
          target: def.target,
        };
      }
      if (isSoftwareGl) {
        requestSoftRender();
      }
    };
    const resizeObserver = new ResizeObserver(onResize);
    resizeObserver.observe(container);

    let currentExplode = 0;
    let currentXray = 0;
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
      const targets = getViewModeTargets(mode);
      const pitch = workingGrip ? Math.PI / 4 : 0;
      const tiltRad = THREE.MathUtils.degToRad(simulation.angleDeg);
      const dirLabel = simulation.direction === 'left' ? 'Влево' : simulation.direction === 'right' ? 'Вправо' : 'Прямо';
      textures.updatePhoneScreen({
        isObstacleAlert: simulation.phoneP1,
        distanceCm: simulation.distanceCm,
        directionLabel: dirLabel,
      });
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
      rig.tiltPivot.rotation.set(currentPitch, 0, currentTiltZ, 'XYZ');

      // Apply exploded-view offsets to all modular sub-assemblies
      for (let i = 0; i < rig.explodableParts.length; i++) {
        const part = rig.explodableParts[i];
        part.object.position.set(
          part.basePos.x + part.explodeOffset.x * currentExplode,
          part.basePos.y + part.explodeOffset.y * currentExplode,
          part.basePos.z + part.explodeOffset.z * currentExplode,
        );
      }

      // Apply X-Ray translucency to outer shells, tube, handle, and sonar pod
      const shellOpacity = 1 - currentXray * 0.78;
      const coverOpacity = 0.96 - currentXray * 0.80;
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

      const width = container.clientWidth;
      const height = container.clientHeight;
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
        _camTargetPos.set(...cameraRequestRef.current.position);
        _camTargetLook.set(...cameraRequestRef.current.target);
        if (selId) {
          _camTargetPos.sub(_camTargetLook).multiplyScalar(shift ? 1.5 : 1).add(anchor);
          _camTargetLook.copy(anchor);
        } else if (workingGrip) {
          _camTargetLook.set(0, 0.44, 0.40);
          _camTargetPos.y += 0.22;
          _camTargetPos.z += 0.40;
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
        camMoving || currentPitch !== pitch ||
        Math.abs(currentExplode - targets.explodeTarget) > 0.002 ||
        Math.abs(currentXray - targets.xrayTarget) > 0.002 ||
        Math.abs(currentTiltZ + tiltRad) > 0.002;

      return transitionsActive || obstacle || simulation.chargingPulse || motorVisible;
    };

    // --- Software-WebGL Paced Render vs GPU 60fps Loop ---
    let renderBusy = false;
    let renderDirty = false;

    const afterDraw = (cb: () => void) => {
      const fast = stateRef.current.simulation.chargingPulse;
      const delay = fast ? 32 : 80;
      const gl = renderer.getContext() as WebGL2RenderingContext;
      if (!gl || typeof gl.fenceSync !== 'function') {
        frameId = window.setTimeout(cb, delay);
        return;
      }
      const sync = gl.fenceSync(gl.SYNC_GPU_COMMANDS_COMPLETE, 0);
      gl.flush();
      const poll = () => {
        if (disposed) {
          if (sync) gl.deleteSync(sync);
          return;
        }
        const status = sync ? gl.getSyncParameter(sync, gl.SYNC_STATUS) : gl.SIGNALED;
        if (status === gl.UNSIGNALED) {
          frameId = window.setTimeout(poll, 5);
        } else {
          if (sync) gl.deleteSync(sync);
          frameId = window.setTimeout(cb, delay);
        }
      };
      frameId = window.setTimeout(poll, 5);
    };

    function requestSoftRender() {
      if (disposed) return;
      if (renderBusy) {
        renderDirty = true;
        return;
      }
      renderBusy = true;
      frameId = requestAnimationFrame(() => {
        if (disposed) return;
        renderDirty = false;
        const now = performance.now();
        const dt = Math.min((now - lastTimeMs) / 1000, 0.12);
        lastTimeMs = now;
        elapsedSec += dt;

        const stillTransitioning = updateSceneStep(dt);
        renderer.render(scene, camera);

        afterDraw(() => {
          renderBusy = false;
          if (disposed) return;
          if (renderDirty || stillTransitioning) {
            requestSoftRender();
          }
        });
      });
    }

    function gpuTick() {
      if (disposed) return;
      const now = performance.now();
      const dt = Math.min((now - lastTimeMs) / 1000, 0.05);
      lastTimeMs = now;
      elapsedSec += dt;

      updateSceneStep(dt);
      renderer.render(scene, camera);
      frameId = requestAnimationFrame(gpuTick);
    }

    wakeRenderRef.current = () => {
      if (isSoftwareGl) {
        requestSoftRender();
      }
    };

    if (isSoftwareGl) {
      requestSoftRender();
    } else {
      frameId = requestAnimationFrame(gpuTick);
    }

    return () => {
      disposed = true;
      wakeRenderRef.current = null;
      cancelAnimationFrame(frameId);
      clearTimeout(frameId);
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
      shadowPlaneGeo.dispose();
      shadowPlaneMat.dispose();
      floorRingGeo.dispose();
      floorRingMat.dispose();
      envTarget.dispose();
      renderer.dispose();
      if (renderer.domElement.parentElement === container) {
        container.removeChild(renderer.domElement);
      }
    };
  }, []);

  return (
    <div className="relative w-full h-full">
      <div
        ref={mountRef}
        className="w-full h-full outline-none"
        aria-label="Интерактивная 3D-модель умной трости Argus Smart Cane"
      />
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
