import { useCallback, useEffect, useState } from 'react';
import { ControlDock } from './components/ControlDock';
import { SpecPanel } from './components/SpecPanel';
import { CANE_COMPONENTS, type ComponentId } from './data/components';
import { CaneViewport } from './scene/CaneViewport';
import { type TiltDirection, type ViewMode } from './sim/telemetry';

export default function App() {
  const [viewMode, setViewMode] = useState<ViewMode>('assembled');
  const [selectedId, setSelectedId] = useState<ComponentId | null>(null);
  const [simulatorOpen, setSimulatorOpen] = useState(false);
  const [distanceCm, setDistanceCm] = useState(105);
  const [tiltDirection, setTiltDirection] = useState<TiltDirection>('center');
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
    <main className="relative h-screen w-screen overflow-hidden bg-[#F8FAFC] select-none">
      <CaneViewport
        viewMode={viewMode}
        selectedId={selectedId}
        distanceCm={distanceCm}
        tiltDirection={tiltDirection}
        resetCameraToken={resetCameraToken}
        onSelectComponent={handleSelectComponent}
      />

      <header className="pointer-events-none fixed top-4 left-4 z-10 max-w-[260px] sm:top-6 sm:left-6 sm:max-w-sm">
        <h1 className="text-base font-bold tracking-[0.06em] text-slate-900 sm:text-lg">
          ARGUS SMART CANE
        </h1>
        <p className="mt-1 text-xs leading-relaxed text-slate-500 sm:text-sm">
          Модульная умная трость · 1.35 м · открытая архитектура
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
        distanceCm={distanceCm}
        onChangeDistance={setDistanceCm}
        tiltDirection={tiltDirection}
        onChangeTilt={setTiltDirection}
        hasSelection={selectedId !== null}
        onResetCamera={handleResetCamera}
        onOpenMobileNodes={() => setMobileSheetOpen((prev) => !prev)}
      />
    </main>
  );
}
