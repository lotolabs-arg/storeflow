import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useAuth } from '@/auth/AuthContext'
import { Spinner } from '@/components/ui'

/**
 * Destino del redirect de Google OAuth (ver OAuth2LoginSuccessHandler en el
 * backend). El token viaja en el fragmento de la URL (`#token=...&expiresAt=...`),
 * nunca en query string, para que no quede registrado en logs del servidor.
 * Lo leemos, lo guardamos y lo borramos de la URL inmediatamente.
 */
export function OAuthCallbackPage() {
  const { setSessionFromToken } = useAuth()
  const navigate = useNavigate()
  const [error, setError] = useState<string | null>(null)
  const handled = useRef(false)

  useEffect(() => {
    if (handled.current) return
    handled.current = true

    const params = new URLSearchParams(window.location.hash.replace(/^#/, ''))
    const token = params.get('token')
    const expiresAt = params.get('expiresAt')
    const oauthError = params.get('error')

    window.history.replaceState(null, '', window.location.pathname)

    if (oauthError === 'not_authorized') {
      setError('Esa cuenta de Google no está autorizada como SUPER_ADMIN.')
      return
    }

    if (!token || !expiresAt) {
      setError('No se recibió un token válido. Intentá iniciar sesión de nuevo.')
      return
    }

    setSessionFromToken(token, expiresAt, 'SUPER_ADMIN')
    navigate('/admin/sucursales', { replace: true })
  }, [navigate, setSessionFromToken])

  if (error) {
    return (
      <div className="flex h-svh flex-col items-center justify-center gap-4 bg-neutral-50 px-4 text-center">
        <p className="text-sm text-danger-600">{error}</p>
        <button
          type="button"
          onClick={() => navigate('/login', { replace: true })}
          className="rounded-md bg-primary-500 px-4 py-2 text-sm font-medium text-white hover:bg-primary-600"
        >
          Volver al login
        </button>
      </div>
    )
  }

  return (
    <div className="flex h-svh items-center justify-center bg-neutral-50">
      <Spinner size={28} />
    </div>
  )
}
