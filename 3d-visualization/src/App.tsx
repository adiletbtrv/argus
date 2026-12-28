import { lazy, Suspense, useCallback, useEffect, useState } from 'react';
import { Accessibility, ArrowLeft, Orbit } from 'lucide-react';
import { AccessibleExplorer } from './components/AccessibleExplorer';
import { ControlDock } from './components/ControlDock';
import { SpecPanel } from './components/SpecPanel';
import { CANE_COMPONENTS, type ComponentId } from './data/components';
import type { LanguageControls } from './language';
import { LanguagePicker } from './LanguagePicker';
import { twinCopy } from './components/twinCopy';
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

export default function App({ onClose, initialDistance, language, onLanguageChange }: LanguageControls & { onClose?: () => void; initialDistance?: number }) {
  const t = twinCopy[language];
  const [accessible, setAccessible] = useState(prefersAccessibleView);
  const [production, setProduction] = useState(prefersProductionModel);
  const [viewMode, setViewMode] = useState<ViewMode>(initialMode);
  const [selectedId, setSelectedId] = useState<ComponentId | null>(null);
  const [workingGrip, setWorkingGrip] = useState(false);
  const [simulatorOpen, setSimulatorOpen] = useState(() => initialDistance !== undefined || new URLSearchParams(location.search).has('demo'));
  const [simulation, updateSensors, controls] = useCaneSimulation(initialDistance);
  useEffect(() => {
    if (initialDistance !== undefined) updateSensors({ distanceCm: initialDistance });
  }, [initialDistance, updateSensors]);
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
      if (e.target instanceof HTMLInputElement || e.target instanceof HTMLTextAreaElement || e.target instanceof HTMLSelectElement) {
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
    if (onClose || location.protocol === 'file:') { setAccessible(!accessible); return; }
    const url = new URL(window.location.href);
    url.searchParams.set('view', accessible ? 'model' : 'accessible');
    if (url.hash === '#argus-nodes' || url.hash === '#argus-simulation') url.hash = '';
    window.history.replaceState(history.state, '', url);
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
    <main lang={language} className={accessible
      ? 'argus-accessible h-dvh overflow-y-auto bg-paper text-lg leading-relaxed text-slate-950'
      : 'argus-studio relative h-dvh w-full overflow-hidden select-none'}>
      <header className={accessible
        ? 'mx-auto w-full max-w-3xl px-4 pt-6 sm:px-8'
        : 'argus-studio-header'}>
        <h1 className={accessible ? 'text-3xl font-extrabold tracking-tight text-slate-900' : 'argus-studio-brand'}>
          {onClose ? (
            <button
              type="button"
              onClick={onClose}
              aria-label={t.back}
              className="inline-flex min-h-11 min-w-11 items-center justify-center gap-2 rounded-full border border-slate-300 bg-white px-3 text-sm font-semibold tracking-normal text-slate-900 hover:bg-slate-100 focus-visible:outline-2 focus-visible:outline-slate-900"
            >
              <ArrowLeft size={18} aria-hidden="true" />
              <b className="hidden md:inline">{t.back}</b>
            </button>
          ) : (
            <>
              <img src="/argus.png" alt="" width="38" height="38" className={accessible ? 'mr-2 inline-block' : undefined} />
              {accessible ? t.brand : <span><b className="md:hidden">ARGUS</b><b className="hidden md:inline">{t.brand}</b> <small>{t.twin}</small></span>}
            </>
          )}
        </h1>
        {accessible && <p className="mt-2 text-slate-800">{t.accessibleIntro}</p>}
        <div className="argus-view-tools">
          <LanguagePicker language={language} onLanguageChange={onLanguageChange} />
          <button
            type="button"
            onClick={toggleAccessible}
            className={accessible
              ? 'my-4 min-h-11 rounded-full bg-brand px-5 font-semibold text-white'
              : 'argus-access-button'}
            aria-label={accessible ? undefined : t.accessibleMode}
          >
            {accessible ? <><ArrowLeft size={16} className="mr-2 inline" aria-hidden="true" />{t.backToModel}</> : (
              <><Accessibility size={18} aria-hidden="true" /><span>{t.accessibleMode}</span></>
            )}
          </button>
        </div>
      </header>

      {accessible ? (
        <AccessibleExplorer language={language} simulation={simulation} onChangeSensors={updateSensors} {...controls} />
      ) : (
        <>
          <div className="argus-model-picker">
            <div className="argus-segment" role="group" aria-label={t.caneVersion}>
              <button type="button" aria-pressed={production} onClick={() => setProduction(true)}>{t.production}</button>
              <button type="button" aria-pressed={!production} onClick={() => setProduction(false)}>{t.prototype}</button>
            </div>
            <p aria-live="polite">{production ? t.productionConcept : t.currentAssembly}</p>
          </div>
          <div className="argus-orbit-hint" aria-hidden="true">
            <Orbit size={18} /> {t.dragToRotate}
          </div>
          <Suspense fallback={<p className="absolute inset-x-4 top-1/2 text-center" role="status">{t.loadingModel}</p>}>
            <CaneViewport
              language={language}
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
            language={language}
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
            language={language}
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
