import { PageHeader } from '@/components/ui'

/** Marcador temporal para pantallas todavía no implementadas en esta etapa del build. */
export function PlaceholderPage({ title, description }: { title: string; description?: string }) {
  return (
    <div>
      <PageHeader title={title} description={description} />
      <div className="rounded-lg border border-dashed border-neutral-300 bg-neutral-50 px-6 py-16 text-center text-sm text-neutral-500">
        Esta pantalla todavía no está implementada.
      </div>
    </div>
  )
}
