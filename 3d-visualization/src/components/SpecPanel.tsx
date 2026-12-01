import { ArrowLeft, ChevronLeft, ChevronRight, X } from 'lucide-react';
import { CANE_COMPONENTS, COMPONENT_BY_ID, type ComponentId } from '../data/components';

export interface SpecPanelProps {
  selectedId: ComponentId | null;
  onSelect: (id: ComponentId | null) => void;
  desktopOpen: boolean;
  onToggleDesktop: () => void;
  mobileOpen: boolean;
  onCloseMobile: () => void;
}

export function SpecPanel({
  selectedId,
  onSelect,
  desktopOpen,
  onToggleDesktop,
  mobileOpen,
  onCloseMobile,
}: SpecPanelProps) {
  const selected = selectedId ? COMPONENT_BY_ID[selectedId] : null;
  const currentIdx = selected ? CANE_COMPONENTS.findIndex((c) => c.id === selected.id) : -1;

  const handlePrev = () => {
    if (currentIdx < 0) return;
    const prevIdx = (currentIdx - 1 + CANE_COMPONENTS.length) % CANE_COMPONENTS.length;
    onSelect(CANE_COMPONENTS[prevIdx].id);
  };

  const handleNext = () => {
    if (currentIdx < 0) return;
    const nextIdx = (currentIdx + 1) % CANE_COMPONENTS.length;
    onSelect(CANE_COMPONENTS[nextIdx].id);
  };

  const renderContent = (isMobile: boolean) => {
    if (!selected) {
      return (
        <div className="flex min-h-0 flex-col">
          <div className="flex items-center justify-between shrink-0 border-b border-slate-200/80 px-5 py-4">
            <div>
              <h2 className="text-sm font-semibold tracking-tight text-slate-900">
                Узлы системы ({CANE_COMPONENTS.length})
              </h2>
              <p className="mt-0.5 text-xs text-slate-500">
                Выберите модуль или кликните на деталь в 3D
              </p>
            </div>
            {isMobile ? (
              <button
                type="button"
                onClick={onCloseMobile}
                aria-label="Закрыть список узлов"
                className="flex h-9 w-9 items-center justify-center rounded-lg text-slate-500 transition-colors hover:bg-slate-100 hover:text-slate-900 focus-visible:outline-2 focus-visible:outline-slate-900"
              >
                <X className="h-4 w-4" />
              </button>
            ) : (
              <button
                type="button"
                onClick={onToggleDesktop}
                aria-label="Свернуть панель узлов"
                className="flex h-8 w-8 items-center justify-center rounded-lg text-slate-400 transition-colors hover:bg-slate-100 hover:text-slate-800 focus-visible:outline-2 focus-visible:outline-slate-900"
              >
                <ChevronRight className="h-4 w-4" />
              </button>
            )}
          </div>

          <div tabIndex={0} role="region" aria-label="Содержимое панели узлов" className="argus-scroll min-h-0 flex-1 touch-pan-y overflow-y-auto overscroll-contain focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-slate-500 px-3 py-3">
            <ul className="space-y-1">
              {CANE_COMPONENTS.map((item) => (
                <li key={item.id}>
                  <button
                    type="button"
                    onClick={() => onSelect(item.id)}
                    className="group flex w-full items-start gap-3 rounded-lg px-3 py-2.5 text-left transition-colors hover:bg-slate-100/90 focus-visible:outline-2 focus-visible:outline-slate-900"
                  >
                    <span className="mt-0.5 font-mono text-xs font-medium tabular-nums text-slate-400 group-hover:text-slate-700">
                      {item.index}
                    </span>
                    <div className="min-w-0 flex-1">
                      <div className="truncate text-sm font-medium text-slate-900">
                        {item.shortName}
                      </div>
                      <div className="mt-0.5 text-xs text-slate-500">
                        {item.category} · {item.locationLabel}
                      </div>
                    </div>
                  </button>
                </li>
              ))}
            </ul>
          </div>
        </div>
      );
    }

    return (
      <div className="flex min-h-0 flex-col">
        <div className="flex items-center justify-between gap-2 shrink-0 border-b border-slate-200/80 px-4 py-3.5">
          <button
            type="button"
            onClick={() => onSelect(null)}
            className="inline-flex items-center gap-1.5 rounded-lg px-2 py-1.5 text-xs font-medium text-slate-600 transition-colors hover:bg-slate-100 hover:text-slate-900 focus-visible:outline-2 focus-visible:outline-slate-900 whitespace-nowrap"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            <span>Все узлы</span>
          </button>

          <div className="flex items-center gap-1">
            <button
              type="button"
              onClick={handlePrev}
              aria-label="Предыдущий узел"
              className="flex h-8 w-8 items-center justify-center rounded-lg text-slate-500 transition-colors hover:bg-slate-100 hover:text-slate-900 focus-visible:outline-2 focus-visible:outline-slate-900"
            >
              <ChevronLeft className="h-4 w-4" />
            </button>
            <span className="px-1 font-mono text-xs tabular-nums text-slate-500">
              {selected.index}/{String(CANE_COMPONENTS.length).padStart(2, '0')}
            </span>
            <button
              type="button"
              onClick={handleNext}
              aria-label="Следующий узел"
              className="flex h-8 w-8 items-center justify-center rounded-lg text-slate-500 transition-colors hover:bg-slate-100 hover:text-slate-900 focus-visible:outline-2 focus-visible:outline-slate-900"
            >
              <ChevronRight className="h-4 w-4" />
            </button>
              <button
                type="button"
                onClick={isMobile ? onCloseMobile : () => onSelect(null)}
                aria-label="Закрыть карточку детали"
                className="ml-1 flex h-8 w-8 items-center justify-center rounded-lg text-slate-500 transition-colors hover:bg-slate-100 hover:text-slate-900"
              >
                <X className="h-4 w-4" />
              </button>
          </div>
        </div>

        <div key={selected.id} tabIndex={0} role="region" aria-label="Содержимое карточки" className="argus-scroll min-h-0 flex-1 touch-pan-y overflow-y-auto overscroll-contain focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-slate-500 px-5 py-4 space-y-5">
          <div>
            <h2 className="text-base font-semibold leading-snug text-slate-900">
              {selected.name}
            </h2>
            <div className="mt-1 text-xs text-slate-500">
              {selected.category} · {selected.locationLabel}
            </div>
            <p className="mt-2.5 text-sm leading-relaxed text-slate-600">
              {selected.purpose}
            </p>
          </div>

          <div className="border-t border-slate-200/80 pt-4">
            <h3 className="text-xs font-semibold text-slate-900">
              Распиновка и связи
            </h3>
            <dl className="mt-2.5 divide-y divide-slate-100">
              {selected.pinout.map((row) => (
                <div key={row.pin} className="py-2">
                  <dt className="font-mono text-xs font-medium text-slate-900">
                    {row.pin}
                  </dt>
                  <dd className="mt-0.5 text-xs leading-relaxed text-slate-600">
                    {row.signal}
                  </dd>
                </div>
              ))}
            </dl>
          </div>

          <div className="border-t border-slate-200/80 pt-4">
            <h3 className="text-xs font-semibold text-slate-900">
              Питание и особенности
            </h3>
            <p className="mt-1.5 text-xs leading-relaxed text-slate-600">
              {selected.powerAndSpec}
            </p>
          </div>

          <div className="border-t border-slate-200/80 pt-4 pb-2">
            <h3 className="text-xs font-semibold text-slate-900">
              Роль в системе Argus
            </h3>
            <p className="mt-1.5 text-xs leading-relaxed text-slate-600">
              {selected.systemRole}
            </p>
          </div>
        </div>
      </div>
    );
  };

  return (
    <>
      <aside
        aria-label="Технические характеристики узлов Argus Smart Cane"
        className="pointer-events-none fixed top-5 right-5 bottom-20 z-20 hidden md:flex items-start justify-end"
      >
        {desktopOpen ? (
          <div className="pointer-events-auto flex min-h-0 max-h-full w-[336px] flex-col overflow-hidden rounded-2xl border border-slate-200/90 bg-white/95 shadow-[0_8px_30px_rgba(15,23,42,0.06)]">
            {renderContent(false)}
          </div>
        ) : (
          <button
            type="button"
            onClick={onToggleDesktop}
            className="pointer-events-auto inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white/95 px-3.5 py-2.5 text-xs font-medium text-slate-800 shadow-sm transition-colors hover:bg-slate-50 focus-visible:outline-2 focus-visible:outline-slate-900 whitespace-nowrap"
          >
            <ChevronLeft className="h-4 w-4 text-slate-500" />
            <span>Узлы системы ({CANE_COMPONENTS.length})</span>
          </button>
        )}
      </aside>

      {mobileOpen && (
        <div
          className="fixed inset-x-0 bottom-16 z-30 md:hidden"
          role="dialog"
          aria-label="Карточка узла Argus Smart Cane"
        >
          <div className="mx-3 mb-3 flex max-h-[min(57dvh,calc(100dvh-5.5rem))] flex-col overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-[0_12px_36px_rgba(15,23,42,0.16)]">
            <div className="flex shrink-0 justify-center pt-2 pb-1">
              <div className="h-1 w-10 rounded-full bg-slate-200" />
            </div>
            {renderContent(true)}
          </div>
        </div>
      )}
    </>
  );
}
