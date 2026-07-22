import { Loader2 } from 'lucide-react'

export function Spinner({ size = 24, className = '' }: { size?: number; className?: string }) {
  return <Loader2 size={size} className={`animate-spin text-primary-500 ${className}`} />
}

/** Ocupa todo el contenedor y centra el spinner; útil como estado de carga de página completa. */
export function FullPageSpinner() {
  return (
    <div className="flex h-full min-h-40 w-full items-center justify-center py-16">
      <Spinner size={28} />
    </div>
  )
}
