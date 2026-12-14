import { lazy, Suspense, useCallback, useEffect, useState } from 'react';
import { AccessibleExplorer } from './components/AccessibleExplorer';
import { ControlDock } from './components/ControlDock';
import { SpecPanel } from './components/SpecPanel';
import { CANE_COMPONENTS, type ComponentId } from './data/components';
import { useCaneSimulation } from './sim/useCaneSimulation';
import { type ViewMode } from './sim/telemetry';

function prefersAccessibleView() {
  return new URLSearchParams(window.location.search).get('view') === 'accessible';
}

const CaneViewport = lazy(() => import('./scene/CaneViewport').then(
  ({ CaneViewport: Viewport }) => ({ default: Viewport }),
));

export default function App() {
  const [accessible, setAccessible] = useState(prefersAccessibleView);
  const [viewMode, setViewMode] = useState<ViewMode>('assembled');
  const [selectedId, setSelectedId] = useState<ComponentId | null>(null);
  const [workingGrip, setWorkingGrip] = useState(false);
  const [simulatorOpen, setSimulatorOpen] = useState(() => location.protocol === 'file:' || new URLSearchParams(location.search).has('demo'));
  const [simulation, updateSensors, controls] = useCaneSimulation();
  const [desktopPanelOpen, setDesktopPanelOpen] = useState(true);
  const [mobileSheetOpen, setMobileSheetOpen] = useState(false);
  const [resetCameraToken, setResetCameraToken] = useState(0);

  const handleSelectComponent = useCallback((id: ComponentId | null) => {
    setSelectedId(id);
    if (id) {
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
    const onPopState = () => setAccessible(prefersAccessibleView());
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

  return (
    <main className={accessible
      ? 'argus-accessible h-dvh overflow-y-auto bg-[#F8FAFC] text-lg leading-relaxed text-slate-950'
      : 'relative h-dvh w-full overflow-hidden bg-[#F8FAFC] select-none'}>
      <header className={accessible
        ? 'mx-auto w-full max-w-3xl px-4 pt-6 sm:px-8'
        : 'pointer-events-none fixed top-4 left-4 z-30 max-w-[260px] sm:top-6 sm:left-6 sm:max-w-sm'}>
        <h1 className={accessible ? 'text-3xl font-bold' : 'text-base font-bold tracking-[0.06em] text-slate-900 sm:text-lg'}>
          <img src="/argus.png" alt="" width="38" height="38" className="mr-2 inline-block" />
          ARGUS SMART CANE
        </h1>
        <p className={accessible ? 'mt-2 text-slate-800' : 'mt-1 text-xs leading-relaxed text-slate-500 sm:text-sm'}>
          {accessible ? 'Симуляция датчиков. Размеры в 3D взяты из ранних чертежей.'
            : 'Симуляция  ·  Геометрия по ранним чертежам'}
        </p>
        <button
          type="button"
          onClick={toggleAccessible}
          className={accessible
            ? 'my-4 min-h-11 rounded-md bg-slate-900 px-4 font-semibold text-white'
            : 'pointer-events-auto mt-2 min-h-11 rounded-lg border border-slate-300 bg-white px-3 text-sm font-semibold text-slate-900 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-slate-900'}
        >
          {accessible ? 'Вернуться к 3D-модели' : 'Доступный режим'}
        </button>
      </header>

      {accessible ? (
        <AccessibleExplorer simulation={simulation} onChangeSensors={updateSensors} {...controls} />
      ) : (
        <>
          <Suspense fallback={<p className="absolute inset-x-4 top-1/2 text-center" role="status">Загрузка 3D-модели</p>}>
            <CaneViewport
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
            onToggleDesktop={() => setDesktopPanelOpen((prev) => !prev)}
            mobileOpen={mobileSheetOpen}
            onCloseMobile={() => setMobileSheetOpen(false)}
          />

          <ControlDock
            viewMode={viewMode}
            onChangeViewMode={setViewMode}
            simulatorOpen={simulatorOpen}
            onToggleSimulator={() => setSimulatorOpen((prev) => !prev)}
            simulation={simulation}
            workingGrip={workingGrip}
            onChangeWorkingGrip={setWorkingGrip}
            onChangeSensors={updateSensors}
            hasSelection={selectedId !== null}
            onResetCamera={handleResetCamera}
            onOpenMobileNodes={() => setMobileSheetOpen((prev) => !prev)}
            {...controls}
          />
        </>
      )}
    </main>
  );
}
