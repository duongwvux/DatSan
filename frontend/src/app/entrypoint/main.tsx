import { StrictMode, type ReactNode } from 'react'
import { createRoot } from 'react-dom/client'
import { RouterProvider } from 'react-router'
import { env } from '@/shared/config'
import { AppProviders } from './app-providers'
import { router } from '@/app/routes/router'
import '@/app/styles/index.css'

async function enableMocking(): Promise<ReactNode> {
  if (!env.enableMocks) return null
  const [{ worker, startMockScheduler }, { MockDevPanel }] = await Promise.all([
    import('@mocks/browser'),
    import('@mocks/dev-panel'),
  ])
  await worker.start({ onUnhandledFrame: 'bypass', quiet: true })
  startMockScheduler()
  return <MockDevPanel />
}

void enableMocking().then((devPanel) => {
  createRoot(document.getElementById('root')!).render(
    <StrictMode>
      <AppProviders>
        <RouterProvider router={router} />
        {devPanel}
      </AppProviders>
    </StrictMode>,
  )
})
