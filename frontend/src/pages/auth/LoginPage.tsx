import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import { LogIn, Store } from 'lucide-react'
import { useAuth } from '@/auth/AuthContext'
import { extractErrorMessage, API_URL } from '@/lib/apiClient'
import { Button, Input } from '@/components/ui'
import type { AccountSummary } from '@/types'

/**
 * Login de Owner/Employee (email + contraseña, JWT propio) y punto de
 * entrada al login de Google para SUPER_ADMIN. Si el email coincide con más
 * de una cuenta (mismo email como Owner en una sucursal y Employee en otra),
 * pide elegir cuál antes de emitir el token.
 */
export function LoginPage() {
  const { login, loginSelect } = useAuth()
  const navigate = useNavigate()

  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [accounts, setAccounts] = useState<AccountSummary[] | null>(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)

  async function handleSubmit(event: FormEvent) {
    event.preventDefault()
    setError(null)
    setLoading(true)
    try {
      const result = await login(email, password)
      if (result.requiresSelection) {
        setAccounts(result.accounts ?? [])
      } else {
        navigate('/', { replace: true })
      }
    } catch (err) {
      setError(extractErrorMessage(err))
    } finally {
      setLoading(false)
    }
  }

  async function handleSelect(accountId: string) {
    setError(null)
    setLoading(true)
    try {
      await loginSelect(email, password, accountId)
      navigate('/', { replace: true })
    } catch (err) {
      setError(extractErrorMessage(err))
    } finally {
      setLoading(false)
    }
  }

  function handleGoogleLogin() {
    window.location.href = `${API_URL}/oauth2/authorization/google`
  }

  return (
    <div className="flex min-h-svh items-center justify-center bg-neutral-50 px-4">
      <div className="w-full max-w-sm">
        <div className="mb-8 flex flex-col items-center gap-2 text-center">
          <div className="flex h-12 w-12 items-center justify-center rounded-md bg-primary-500 text-white shadow-sm">
            <Store size={22} />
          </div>
          <h1 className="text-xl font-semibold text-neutral-900">StoreFlow</h1>
          <p className="text-sm text-neutral-500">Punto de venta y stock para tu comercio</p>
        </div>

        <div className="rounded-lg border border-neutral-200 bg-white p-6 shadow-sm">
          {accounts ? (
            <div className="flex flex-col gap-3">
              <p className="text-sm text-neutral-600">
                Ese email está asociado a más de una cuenta. Elegí con cuál querés ingresar:
              </p>
              {accounts.map((account) => (
                <button
                  key={account.accountId}
                  type="button"
                  disabled={loading}
                  onClick={() => handleSelect(account.accountId)}
                  className="flex flex-col items-start rounded-md border border-neutral-200 px-4 py-3 text-left hover:bg-neutral-50 disabled:opacity-60"
                >
                  <span className="text-sm font-medium text-neutral-800">{account.branchName}</span>
                  <span className="text-xs text-neutral-500">
                    {account.role === 'OWNER' ? 'Dueño' : 'Empleado'}
                  </span>
                </button>
              ))}
              {error && <p className="text-sm text-danger-600">{error}</p>}
              <button
                type="button"
                onClick={() => setAccounts(null)}
                className="text-sm text-neutral-500 hover:underline"
              >
                Volver
              </button>
            </div>
          ) : (
            <form onSubmit={handleSubmit} className="flex flex-col gap-4">
              <Input
                label="Email"
                type="email"
                name="email"
                autoComplete="username"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
              />
              <Input
                label="Contraseña"
                type="password"
                name="password"
                autoComplete="current-password"
                required
                value={password}
                onChange={(e) => setPassword(e.target.value)}
              />
              {error && <p className="text-sm text-danger-600">{error}</p>}
              <Button type="submit" loading={loading} className="w-full">
                <LogIn size={16} />
                Ingresar
              </Button>
            </form>
          )}
        </div>

        {!accounts && (
          <button
            type="button"
            onClick={handleGoogleLogin}
            className="mt-4 flex w-full items-center justify-center gap-2 rounded-md border border-neutral-300 bg-white px-4 py-2.5 text-sm font-medium text-neutral-700 shadow-sm hover:bg-neutral-50"
          >
            Ingresar con Google (Super Admin)
          </button>
        )}
      </div>
    </div>
  )
}
