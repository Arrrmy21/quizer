import { useEffect, useState } from 'react'
import { fetchPing } from './api/client'

type PingState = { kind: 'loading' } | { kind: 'ok'; status: string } | { kind: 'error'; message: string }

function App() {
  const [ping, setPing] = useState<PingState>({ kind: 'loading' })

  useEffect(() => {
    fetchPing()
      .then((body) => setPing({ kind: 'ok', status: body.status }))
      .catch((error: unknown) =>
        setPing({ kind: 'error', message: error instanceof Error ? error.message : String(error) }),
      )
  }, [])

  return (
    <main>
      <h1>Quizer Admin</h1>
      {ping.kind === 'loading' && <p>Checking backend…</p>}
      {ping.kind === 'ok' && <p>Backend status: {ping.status}</p>}
      {ping.kind === 'error' && <p role="alert">Backend unavailable: {ping.message}</p>}
    </main>
  )
}

export default App
