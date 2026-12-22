import { useState } from 'react'
import { QuestionsPage } from './questions/QuestionsPage'
import { TopicsPage } from './topics/TopicsPage'

type Tab = 'questions' | 'topics'

function App() {
  const [tab, setTab] = useState<Tab>('questions')

  return (
    <div className="app">
      <header className="app-header">
        <h1>Quizer Admin</h1>
        <nav>
          <button type="button" aria-current={tab === 'questions' ? 'page' : undefined} onClick={() => setTab('questions')}>
            Questions
          </button>{' '}
          <button type="button" aria-current={tab === 'topics' ? 'page' : undefined} onClick={() => setTab('topics')}>
            Topics
          </button>
        </nav>
      </header>
      <main>{tab === 'questions' ? <QuestionsPage /> : <TopicsPage />}</main>
    </div>
  )
}

export default App
