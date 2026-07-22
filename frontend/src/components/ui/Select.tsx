import { forwardRef, type SelectHTMLAttributes } from 'react'
import { ChevronDown } from 'lucide-react'

interface SelectProps extends SelectHTMLAttributes<HTMLSelectElement> {
  label?: string
  error?: string
}

export const Select = forwardRef<HTMLSelectElement, SelectProps>(function Select(
  { label, error, className = '', id, children, ...rest },
  ref,
) {
  const selectId = id ?? rest.name
  return (
    <label className="flex flex-col gap-1.5 text-sm" htmlFor={selectId}>
      {label && <span className="font-medium text-neutral-700">{label}</span>}
      <div className="relative">
        <select
          ref={ref}
          id={selectId}
          className={`h-10 w-full appearance-none rounded-md border bg-white px-3 pr-9 text-sm text-neutral-800 focus:outline-none focus:ring-2 focus:ring-primary-200 disabled:bg-neutral-100 disabled:text-neutral-500 ${
            error ? 'border-danger-500' : 'border-neutral-300'
          } ${className}`}
          {...rest}
        >
          {children}
        </select>
        <ChevronDown size={16} className="pointer-events-none absolute right-3 top-1/2 -translate-y-1/2 text-neutral-400" />
      </div>
      {error && <span className="text-xs text-danger-600">{error}</span>}
    </label>
  )
})
