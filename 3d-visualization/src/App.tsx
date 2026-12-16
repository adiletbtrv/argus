import { lazy, Suspense, useCallback, useEffect, useState } from 'react';
import { Accessibility, ArrowLeft, Orbit } from 'lucide-react';
import { AccessibleExplorer } from './components/AccessibleExplorer';
import { ControlDock } from './components/ControlDock';
import { SpecPanel } from './components/SpecPanel';
import { CANE_COMPONENTS, type ComponentId } from './data/components';
import { useCaneSimulation } from './sim/useCaneSimulation';
import { type ViewMode } from './sim/telemetry';

function prefersAccessibleView() {
  return new URLSearchParams(window.location.search).get('view') === 'accessible';
}

function prefersProductionModel() {
  return !new URLSearchParams(window.location.search).has('prototype');
}

function initialMode(): ViewMode {
  const mode = new URLSearchParams(window.location.search).get('mode');
  return mode === 'exploded' || mode === 'xray' ? mode : 'assembled';
}

const CaneViewport = lazy(() => import('./scene/CaneViewport').then(
  ({ CaneViewport: Viewport }) => ({ default: Viewport }),
));

export default function App() {
  const [accessible, setAccessible] = useState(prefersAccessibleView);
  const [production, setProduction] = useState(prefersProductionModel);
  const [viewMode, setViewMode] = useState<ViewMode>(initialMode);
  const [selectedId, setSelectedId] = useState<ComponentId | null>(null);
  const [workingGrip, setWorkingGrip] = useState(false);
  const [simulatorOpen, setSimulatorOpen] = useState(() => new URLSearchParams(location.search).has('demo'));
  const [simulation, updateSensors, controls] = useCaneSimulation();
  const [desktopPanelOpen, setDesktopPanelOpen] = useState(false);
  const [mobileSheetOpen, setMobileSheetOpen] = useState(false);
  const [resetCameraToken, setResetCameraToken] = useState(0);

  const handleSelectComponent = useCallback((id: ComponentId | null) => {
    setSelectedId(id);
    if (id) {
      setSimulatorOpen(false);
      setDesktopPanelOpen(true);
      if (window.innerWidth < 768) {
        setMobileSheetOpen(true);
      }
      const comp = CANE_COMPONENTS.find((c) => c.id === id);
      if (comp?.isInternal) {
        setViewMode((prev) => (prev === 'assembled' ? 'xray' : prev));
      }
    }
  }, []);

  const handleResetCamera = useCallback(() => {
    setSelectedId(null);
    setMobileSheetOpen(false);
    setResetCameraToken((n) => n + 1);
  }, []);

  useEffect(() => {
    if (accessible) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.target instanceof HTMLInputElement || e.target instanceof HTMLTextAreaElement) {
        return;
      }
      if (e.key === '1') setViewMode('assembled');
      else if (e.key === '2') setViewMode('xray');
      else if (e.key === '3') setViewMode('exploded');
      else if (e.key === 'Escape') {
        setSelectedId(null);
        setMobileSheetOpen(false);
        setResetCameraToken((n) => n + 1);
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [accessible]);

  useEffect(() => {
    const onPopState = () => {
      setAccessible(prefersAccessibleView());
      setProduction(prefersProductionModel());
    };
    window.addEventListener('popstate', onPopState);
    return () => window.removeEventListener('popstate', onPopState);
  }, []);

  function toggleAccessible() {
    const url = new URL(window.location.href);
    if (accessible) url.searchParams.delete('view');
    else url.searchParams.set('view', 'accessible');
    if (url.hash === '#argus-nodes' || url.hash === '#argus-simulation') url.hash = '';
    window.history.replaceState(null, '', url);
    setAccessible(!accessible);
  }

  function toggleSimulator() {
    setDesktopPanelOpen(false);
    setMobileSheetOpen(false);
    setSimulatorOpen((prev) => !prev);
  }

  function toggleMobileNodes() {
    setSimulatorOpen(false);
    setMobileSheetOpen((prev) => !prev);
  }

  return (
    <main className={accessible
      ? 'argus-accessible h-dvh overflow-y-auto bg-paper text-lg leading-relaxed text-slate-950'
      : 'argus-studio relative h-dvh w-full overflow-hidden select-none'}>
      <header className={accessible
        ? 'mx-auto w-full max-w-3xl px-4 pt-6 sm:px-8'
        : 'argus-studio-header'}>
        <h1 className={accessible ? 'text-3xl font-extrabold tracking-tight text-slate-900' : 'argus-studio-brand'}>
          <img src="/argus.png" alt="" width="38" height="38" className={accessible ? 'mr-2 inline-block' : undefined} />
          {accessible ? 'ARGUS SMART CANE' : <span>ARGUS <strong>SMART CANE</strong> <small>Digital Twin</small></span>}
        </h1>
        {accessible && <p className="mt-2 text-slate-800">Симуляция датчиков и описание узлов трости.</p>}
        <button
          type="button"
          onClick={toggleAccessible}
          className={accessible
            ? 'my-4 min-h-11 rounded-full bg-brand px-5 font-semibold text-white'
            : 'argus-access-button'}
          aria-label={accessible ? undefined : 'Доступный режим'}
        >
          {accessible ? <><ArrowLeft size={16} className="mr-2 inline" aria-hidden="true" />Вернуться к 3D-модели</> : (
            <><Accessibility size={18} aria-hidden="true" /><span>Доступный режим</span></>
          )}
        </button>
      </header>

      {accessible ? (
        <AccessibleExplorer simulation={simulation} onChangeSensors={updateSensors} {...controls} />
      ) : (
        <>
          <div className="argus-model-picker">
            <div className="argus-segment" role="group" aria-label="Версия трости">
              <button type="button" aria-pressed={production} onClick={() => setProduction(true)}>Серия</button>
              <button type="button" aria-pressed={!production} onClick={() => setProduction(false)}>Прототип</button>
            </div>
            <p aria-live="polite">{production ? 'Концепт серийной версии' : 'Модель текущей сборки'}</p>
          </div>
          <div className="argus-orbit-hint" aria-hidden="true">
            <Orbit size={18} /> Потяните, чтобы повернуть
          </div>
          <Suspense fallback={<p className="absolute inset-x-4 top-1/2 text-center" role="status">Загрузка 3D-модели</p>}>
            <CaneViewport
              production={production}
              viewMode={viewMode}
              selectedId={selectedId}
              simulation={simulation}
              workingGrip={workingGrip}
              resetCameraToken={resetCameraToken}
              mobileSheetOpen={mobileSheetOpen}
              onSelectComponent={handleSelectComponent}
            />
          </Suspense>

          <SpecPanel
            selectedId={selectedId}
            onSelect={handleSelectComponent}
            desktopOpen={desktopPanelOpen}
            onToggleDesktop={() => {
              setSimulatorOpen(false);
              setDesktopPanelOpen((prev) => !prev);
            }}
            mobileOpen={mobileSheetOpen}
            onCloseMobile={() => setMobileSheetOpen(false)}
          />

          <ControlDock
            viewMode={viewMode}
            onChangeViewMode={setViewMode}
            simulatorOpen={simulatorOpen}
            onToggleSimulator={toggleSimulator}
            simulation={simulation}
            workingGrip={workingGrip}
            onChangeWorkingGrip={setWorkingGrip}
            onChangeSensors={updateSensors}
            onResetCamera={handleResetCamera}
            mobileNodesOpen={mobileSheetOpen}
            onOpenMobileNodes={toggleMobileNodes}
            {...controls}
          />
        </>
      )}
    </main>
  );
}
