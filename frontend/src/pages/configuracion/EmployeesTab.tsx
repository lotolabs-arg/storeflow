import { useState } from 'react'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { KeyRound, Pencil, Plus, Users } from 'lucide-react'
import { employeeApi } from '@/lib/api'
import { extractErrorMessage } from '@/lib/apiClient'
import { Badge, Button, Card, EmptyState, FullPageSpinner, useToast } from '@/components/ui'
import type { EmployeeResponse } from '@/types'
import { EmployeeFormModal } from './EmployeeFormModal'
import { ResetEmployeePasswordModal } from './ResetEmployeePasswordModal'

export function EmployeesTab({ branchId }: { branchId: string }) {
  const { showToast } = useToast()
  const queryClient = useQueryClient()
  const [modalOpen, setModalOpen] = useState(false)
  const [editing, setEditing] = useState<EmployeeResponse | null>(null)
  const [resetting, setResetting] = useState<EmployeeResponse | null>(null)

  const employeesQuery = useQuery({
    queryKey: ['employees', branchId],
    queryFn: () => employeeApi.getByBranchId(branchId),
  })

  function invalidate() {
    queryClient.invalidateQueries({ queryKey: ['employees', branchId] })
  }

  async function toggleActive(employee: EmployeeResponse) {
    try {
      await employeeApi.updateActive(employee.id, { active: !employee.active })
      showToast(employee.active ? 'Empleado desactivado' : 'Empleado activado', 'success')
      invalidate()
    } catch (err) {
      showToast(extractErrorMessage(err), 'error')
    }
  }

  function openCreate() {
    setEditing(null)
    setModalOpen(true)
  }

  const employees = employeesQuery.data ?? []

  return (
    <div>
      <div className="mb-3 flex justify-end">
        <Button size="sm" onClick={openCreate}>
          <Plus size={15} />
          Nuevo empleado
        </Button>
      </div>

      {employeesQuery.isLoading ? (
        <FullPageSpinner />
      ) : employees.length === 0 ? (
        <EmptyState icon={Users} title="No hay empleados" description="Creá el primero para que pueda usar el POS." />
      ) : (
        <Card className="overflow-x-auto">
          <table className="w-full min-w-[560px] text-sm">
            <thead>
              <tr className="border-b border-neutral-200 text-left text-xs uppercase tracking-wide text-neutral-500">
                <th className="px-4 py-3 font-medium">Nombre</th>
                <th className="px-4 py-3 font-medium">Email</th>
                <th className="px-4 py-3 font-medium">Teléfono</th>
                <th className="px-4 py-3 font-medium">Estado</th>
                <th className="px-4 py-3 text-right font-medium">Acciones</th>
              </tr>
            </thead>
            <tbody>
              {employees.map((employee) => (
                <tr key={employee.id} className="border-b border-neutral-100 last:border-0">
                  <td className="px-4 py-3 font-medium text-neutral-800">{employee.fullName}</td>
                  <td className="px-4 py-3 text-neutral-600">{employee.email}</td>
                  <td className="px-4 py-3 text-neutral-600">{employee.telephoneNumber}</td>
                  <td className="px-4 py-3">
                    <Badge variant={employee.active ? 'success' : 'neutral'}>
                      {employee.active ? 'Activo' : 'Inactivo'}
                    </Badge>
                  </td>
                  <td className="px-4 py-3">
                    <div className="flex justify-end gap-2">
                      <button
                        type="button"
                        onClick={() => {
                          setEditing(employee)
                          setModalOpen(true)
                        }}
                        className="rounded-sm p-1.5 text-neutral-400 hover:bg-neutral-100 hover:text-neutral-700"
                        aria-label="Editar"
                      >
                        <Pencil size={15} />
                      </button>
                      <button
                        type="button"
                        onClick={() => setResetting(employee)}
                        className="rounded-sm p-1.5 text-neutral-400 hover:bg-neutral-100 hover:text-neutral-700"
                        aria-label="Resetear contraseña"
                      >
                        <KeyRound size={15} />
                      </button>
                      <button
                        type="button"
                        onClick={() => toggleActive(employee)}
                        className="text-xs font-medium text-primary-600 hover:underline"
                      >
                        {employee.active ? 'Desactivar' : 'Activar'}
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </Card>
      )}

      <EmployeeFormModal
        open={modalOpen}
        onClose={() => setModalOpen(false)}
        onSaved={invalidate}
        branchId={branchId}
        employee={editing}
      />
      <ResetEmployeePasswordModal open={!!resetting} onClose={() => setResetting(null)} employee={resetting} />
    </div>
  )
}
