import { ArrowLeft, ChevronLeft, ChevronRight, X } from 'lucide-react';
import { componentsFor, type ComponentId } from '../data/components';
import type { Language } from '../language';
import { twinCopy } from './twinCopy';

export interface SpecPanelProps {
  language: Language;
  selectedId: ComponentId | null;
  onSelect: (id: ComponentId | null) => void;
  desktopOpen: boolean;
  onToggleDesktop: () => void;
  mobileOpen: boolean;
  onCloseMobile: () => void;
}

export function SpecPanel({
  language,
  selectedId,
  onSelect,
  desktopOpen,
  onToggleDesktop,
  mobileOpen,
  onCloseMobile,
}: SpecPanelProps) {
  const t = twinCopy[language];
  const components = componentsFor(language);
  const currentIdx = components.findIndex((component) => component.id === selectedId);
  const selected = components[currentIdx];

  const handlePrev = () => {
    if (currentIdx < 0) return;
    const prevIdx = (currentIdx - 1 + components.length) % components.length;
    onSelect(components[prevIdx].id);
  };

  const handleNext = () => {
    if (currentIdx < 0) return;
    const nextIdx = (currentIdx + 1) % components.length;
    onSelect(components[nextIdx].id);
  };

  const renderContent = (isMobile: boolean) => {
    if (!selected) {
      return (
        <div className="flex min-h-0 flex-col">
          <div className="flex items-center justify-between shrink-0 border-b border-slate-200/80 px-5 py-4">
            <div>
              <h2 className="text-sm font-semibold tracking-tight text-slate-900">
                {t.systemComponents} ({components.length})
              </h2>
              <p className="mt-0.5 text-xs text-slate-500">
                {t.chooseModule}
              </p>
            </div>
            {isMobile ? (
              <button
                type="button"
                onClick={onCloseMobile}
                aria-label={t.closeComponentList}
                className="flex h-9 w-9 items-center justify-center rounded-lg text-slate-500 transition-colors hover:bg-slate-100 hover:text-slate-900 focus-visible:outline-2 focus-visible:outline-slate-900"
              >
                <X className="h-4 w-4" />
              </button>
            ) : (
              <button
                type="button"
                onClick={onToggleDesktop}
                aria-label={t.collapsePanel}
                className="flex h-8 w-8 items-center justify-center rounded-lg text-slate-400 transition-colors hover:bg-slate-100 hover:text-slate-800 focus-visible:outline-2 focus-visible:outline-slate-900"
              >
                <ChevronRight className="h-4 w-4" />
              </button>
            )}
          </div>

          <div tabIndex={0} role="region" aria-label={t.panelContent} className="argus-scroll min-h-0 flex-1 touch-pan-y overflow-y-auto overscroll-contain focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-slate-500 px-3 py-3">
            <ul className="space-y-1">
              {components.map((item) => (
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
            <span>{t.allComponents}</span>
          </button>

          <div className="flex items-center gap-1">
            <button
              type="button"
              onClick={handlePrev}
              aria-label={t.previousComponent}
              className="flex h-8 w-8 items-center justify-center rounded-lg text-slate-500 transition-colors hover:bg-slate-100 hover:text-slate-900 focus-visible:outline-2 focus-visible:outline-slate-900"
            >
              <ChevronLeft className="h-4 w-4" />
            </button>
            <span className="px-1 font-mono text-xs tabular-nums text-slate-500">
              {selected.index}/{String(components.length).padStart(2, '0')}
            </span>
            <button
              type="button"
              onClick={handleNext}
              aria-label={t.nextComponent}
              className="flex h-8 w-8 items-center justify-center rounded-lg text-slate-500 transition-colors hover:bg-slate-100 hover:text-slate-900 focus-visible:outline-2 focus-visible:outline-slate-900"
            >
              <ChevronRight className="h-4 w-4" />
            </button>
              <button
                type="button"
                onClick={isMobile ? onCloseMobile : () => onSelect(null)}
                aria-label={t.closeDetails}
                className="ml-1 flex h-8 w-8 items-center justify-center rounded-lg text-slate-500 transition-colors hover:bg-slate-100 hover:text-slate-900"
              >
                <X className="h-4 w-4" />
              </button>
          </div>
        </div>

        <div key={selected.id} tabIndex={0} role="region" aria-label={t.detailsContent} className="argus-scroll min-h-0 flex-1 touch-pan-y overflow-y-auto overscroll-contain focus-visible:outline-2 focus-visible:-outline-offset-2 focus-visible:outline-slate-500 px-5 py-4 space-y-5">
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
              {t.pinout}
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
              {t.powerFeatures}
            </h3>
            <p className="mt-1.5 text-xs leading-relaxed text-slate-600">
              {selected.powerAndSpec}
            </p>
          </div>

          <div className="border-t border-slate-200/80 pt-4 pb-2">
            <h3 className="text-xs font-semibold text-slate-900">
              {t.argusRole}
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
        aria-label={t.argusSpecs}
        className="argus-spec pointer-events-none fixed bottom-20 z-20 hidden items-start justify-end md:flex"
      >
        {desktopOpen ? (
          <div className="argus-surface pointer-events-auto flex min-h-0 max-h-full w-[320px] flex-col overflow-hidden rounded-2xl">
            {renderContent(false)}
          </div>
        ) : (
          <button
            type="button"
            onClick={onToggleDesktop}
            className="argus-surface pointer-events-auto inline-flex min-h-11 items-center gap-2 rounded-xl px-3.5 text-xs font-semibold text-slate-800 transition-colors hover:bg-slate-50 focus-visible:outline-2 focus-visible:outline-slate-900 whitespace-nowrap"
          >
            <ChevronLeft className="h-4 w-4 text-slate-500" />
            <span>{t.caneComponents}</span>
          </button>
        )}
      </aside>

      {mobileOpen && (
        <div
          className="argus-node-sheet fixed inset-x-0 z-30 md:hidden"
          role="dialog"
          aria-label={t.argusComponent}
        >
          <div className="mx-3 mb-3 flex max-h-[min(57dvh,calc(100dvh-5.5rem))] flex-col overflow-hidden rounded-2xl argus-surface">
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
