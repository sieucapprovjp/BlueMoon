import { Outlet } from 'react-router'

// Shared application shell. Authenticated chrome (navigation, user menu)
// arrives with the authentication feature once the API is specified.
export function ShellLayout() {
  return (
    <div className="flex min-h-screen flex-col">
      <Outlet />
    </div>
  )
}
