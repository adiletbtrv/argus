import { useCallback, useEffect, useState } from 'react';
import { ControlDock } from './components/ControlDock';
import { SpecPanel } from './components/SpecPanel';
import { CANE_COMPONENTS, type ComponentId } from './data/components';
import { useCaneSimulation } from './sim/useCaneSimulation';
import { CaneViewport } from './scene/CaneViewport';
import { type ViewMode } from './sim/telemetry';

export default function App() {
  const [viewMode, setViewMode] = useState<ViewMode>('assembled');
  const [selectedId, setSelectedId] = useState<ComponentId | null>(null);
  const [workingGrip, setWorkingGrip] = useState(false);
  const [simulatorOpen, setSimulatorOpen] = useState(false);
  const [simulation, updateSensors] = useCaneSimulation();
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
  }, []);

  return (
    <main className="relative h-dvh w-full overflow-hidden bg-[#F8FAFC] select-none">
      <CaneViewport
        viewMode={viewMode}
        selectedId={selectedId}
        simulation={simulation}
        workingGrip={workingGrip}
        resetCameraToken={resetCameraToken}
        mobileSheetOpen={mobileSheetOpen}
        onSelectComponent={handleSelectComponent}
      />

      <header className="pointer-events-none fixed top-4 left-4 z-10 max-w-[260px] sm:top-6 sm:left-6 sm:max-w-sm">
        <h1 className="text-base font-bold tracking-[0.06em] text-slate-900 sm:text-lg">
          ARGUS SMART CANE
        </h1>
        <p className="mt-1 text-xs leading-relaxed text-slate-500 sm:text-sm">
          Модульная умная трость · около 1,20 м · открытая архитектура
        </p>
      </header>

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
      />
    </main>
  );
}
