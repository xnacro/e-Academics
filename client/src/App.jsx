import { AuthRoutes } from './features/auth/AuthRoutes'
import { AuthLayout } from './layouts/AuthLayout'

export default function App() {
  return <AuthLayout><AuthRoutes/></AuthLayout>
}
