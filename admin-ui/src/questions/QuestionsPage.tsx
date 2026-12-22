import { type FormEvent, useEffect, useMemo, useState } from 'react'
import { describeError } from '../api/client'
import {
  createQuestion,
  deleteQuestion,
  getQuestion,
  type PageResponse,
  type Question,
  type QuestionRequest,
  type QuestionSummary,
  searchQuestions,
  updateQuestion,
} from '../api/questions'
import { fetchTopicTree } from '../api/topics'
import { ErrorBanner } from '../components/ErrorBanner'
import { flattenTopics, type TopicOption } from '../topics/treeUtils'
import { QuestionForm } from './QuestionForm'

const PAGE_SIZE = 20

interface Filters {
  topicId: string
  includeDescendants: boolean
  q: string
}

type Editing = { kind: 'new' } | { kind: 'edit'; question: Question }

export function QuestionsPage() {
  const [topics, setTopics] = useState<TopicOption[]>([])
  const [filters, setFilters] = useState<Filters>({ topicId: '', includeDescendants: true, q: '' })
  const [applied, setApplied] = useState<Filters>(filters)
  const [page, setPage] = useState(0)
  const [result, setResult] = useState<PageResponse<QuestionSummary> | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [editing, setEditing] = useState<Editing | null>(null)
  const [refreshKey, setRefreshKey] = useState(0)

  const topicLabels = useMemo(() => new Map(topics.map((t) => [t.id, t.label])), [topics])

  useEffect(() => {
    let cancelled = false
    fetchTopicTree()
      .then((tree) => {
        if (!cancelled) {
          setTopics(flattenTopics(tree))
        }
      })
      .catch((e: unknown) => {
        if (!cancelled) {
          setError(describeError(e))
        }
      })
    return () => {
      cancelled = true
    }
  }, [])

  useEffect(() => {
    let cancelled = false
    searchQuestions({
      topicId: applied.topicId ? Number(applied.topicId) : undefined,
      includeDescendants: applied.includeDescendants,
      q: applied.q.trim() || undefined,
      page,
      size: PAGE_SIZE,
    })
      .then((r) => {
        if (cancelled) {
          return
        }
        if (r.content.length === 0 && page > 0) {
          // The page emptied (e.g. its last question was deleted): show the last page that exists.
          setPage(Math.max(0, r.totalPages - 1))
          return
        }
        setResult(r)
      })
      .catch((e: unknown) => {
        if (!cancelled) {
          setError(describeError(e))
        }
      })
    return () => {
      cancelled = true
    }
  }, [applied, page, refreshKey])

  function applyFilters(event: FormEvent) {
    event.preventDefault()
    setPage(0)
    setApplied(filters)
  }

  async function startEdit(id: number) {
    setError(null)
    try {
      setEditing({ kind: 'edit', question: await getQuestion(id) })
    } catch (e) {
      setError(describeError(e))
    }
  }

  async function save(request: QuestionRequest) {
    if (editing?.kind === 'edit') {
      await updateQuestion(editing.question.id, request)
    } else {
      await createQuestion(request)
    }
    setEditing(null)
    setRefreshKey((k) => k + 1)
  }

  async function remove(summary: QuestionSummary) {
    if (!window.confirm(`Delete question #${summary.id}?`)) {
      return
    }
    setError(null)
    try {
      await deleteQuestion(summary.id)
      setRefreshKey((k) => k + 1)
    } catch (e) {
      setError(describeError(e))
    }
  }

  return (
    <section>
      <div className="page-header">
        <h2>Questions</h2>
        <button type="button" onClick={() => setEditing({ kind: 'new' })} disabled={editing !== null}>
          New question
        </button>
      </div>
      <ErrorBanner message={error} onDismiss={() => setError(null)} />

      {editing && (
        <QuestionForm
          key={editing.kind === 'edit' ? editing.question.id : 'new'}
          topics={topics}
          initial={editing.kind === 'edit' ? editing.question : null}
          defaultTopicId={applied.topicId ? Number(applied.topicId) : undefined}
          onSave={save}
          onCancel={() => setEditing(null)}
        />
      )}

      <form className="filters" onSubmit={applyFilters} aria-label="Filters">
        <select
          aria-label="Topic filter"
          value={filters.topicId}
          onChange={(e) => setFilters({ ...filters, topicId: e.target.value })}
        >
          <option value="">All topics</option>
          {topics.map((t) => (
            <option key={t.id} value={t.id}>
              {t.label}
            </option>
          ))}
        </select>
        <label className="inline">
          <input
            type="checkbox"
            checked={filters.includeDescendants}
            onChange={(e) => setFilters({ ...filters, includeDescendants: e.target.checked })}
          />
          include subtopics
        </label>
        <input
          aria-label="Search text"
          placeholder="Search text…"
          value={filters.q}
          onChange={(e) => setFilters({ ...filters, q: e.target.value })}
        />
        <button type="submit">Search</button>
      </form>

      {result && result.content.length === 0 && <p>No questions found.</p>}
      {result && result.content.length > 0 && (
        <table className="questions">
          <thead>
            <tr>
              <th>#</th>
              <th>Question</th>
              <th>Topic</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {result.content.map((q) => (
              <tr key={q.id}>
                <td>{q.id}</td>
                <td className="question-text">{q.text}</td>
                <td>{topicLabels.get(q.topicId) ?? q.topicId}</td>
                <td className="row-actions">
                  <button type="button" onClick={() => void startEdit(q.id)}>
                    Edit
                  </button>
                  <button type="button" className="danger" onClick={() => void remove(q)}>
                    Delete
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      {result && result.totalPages > 1 && (
        <div className="pager">
          <button type="button" disabled={page === 0} onClick={() => setPage(page - 1)}>
            Previous
          </button>
          <span>
            Page {result.page + 1} of {result.totalPages} ({result.totalElements} questions)
          </span>
          <button type="button" disabled={page + 1 >= result.totalPages} onClick={() => setPage(page + 1)}>
            Next
          </button>
        </div>
      )}
    </section>
  )
}
