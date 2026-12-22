import { type FormEvent, useEffect, useMemo, useState } from 'react'
import { describeError } from '../api/client'
import { createTopic, deleteTopic, fetchTopicTree, type TopicNode, updateTopic } from '../api/topics'
import { ErrorBanner } from '../components/ErrorBanner'
import { TopicTree } from './TopicTree'
import { findParentId, flattenTopics, subtreeIds } from './treeUtils'

type FormState =
  | { mode: 'create'; parent: TopicNode | null }
  | { mode: 'rename'; target: TopicNode }
  | { mode: 'move'; target: TopicNode }

const ROOT = ''

export function TopicsPage() {
  const [tree, setTree] = useState<TopicNode[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [form, setForm] = useState<FormState | null>(null)
  const [name, setName] = useState('')
  const [newParent, setNewParent] = useState(ROOT)
  const [refreshKey, setRefreshKey] = useState(0)

  useEffect(() => {
    let cancelled = false
    fetchTopicTree()
      .then((nodes) => {
        if (!cancelled) {
          setTree(nodes)
        }
      })
      .catch((e: unknown) => {
        if (!cancelled) {
          setError(describeError(e))
        }
      })
      .finally(() => {
        if (!cancelled) {
          setLoading(false)
        }
      })
    return () => {
      cancelled = true
    }
  }, [refreshKey])

  const reload = () => setRefreshKey((key) => key + 1)

  const moveOptions = useMemo(() => {
    if (form?.mode !== 'move') {
      return []
    }
    const excluded = subtreeIds(form.target)
    return flattenTopics(tree).filter((option) => !excluded.has(option.id))
  }, [form, tree])

  function open(next: FormState) {
    setError(null)
    setForm(next)
    setName(next.mode === 'create' ? '' : next.target.name)
    if (next.mode === 'move') {
      const parentId = findParentId(tree, next.target.id)
      setNewParent(parentId == null ? ROOT : String(parentId))
    }
  }

  async function submit(event: FormEvent) {
    event.preventDefault()
    if (!form) {
      return
    }
    try {
      if (form.mode === 'create') {
        await createTopic(name, form.parent?.id ?? null)
      } else if (form.mode === 'rename') {
        await updateTopic(form.target.id, name, findParentId(tree, form.target.id) ?? null)
      } else {
        await updateTopic(form.target.id, form.target.name, newParent === ROOT ? null : Number(newParent))
      }
      setForm(null)
      reload()
    } catch (e) {
      setError(describeError(e))
    }
  }

  async function remove(node: TopicNode) {
    if (!window.confirm(`Delete topic "${node.name}"?`)) {
      return
    }
    setError(null)
    try {
      await deleteTopic(node.id)
      reload()
    } catch (e) {
      setError(describeError(e))
    }
  }

  return (
    <section>
      <div className="page-header">
        <h2>Topics</h2>
        <button type="button" onClick={() => open({ mode: 'create', parent: null })}>
          New root topic
        </button>
      </div>
      <ErrorBanner message={error} onDismiss={() => setError(null)} />

      {form && (
        <form className="panel" onSubmit={submit} aria-label="Topic form">
          <h3>
            {form.mode === 'create' && (form.parent ? `New topic under "${form.parent.name}"` : 'New root topic')}
            {form.mode === 'rename' && `Rename "${form.target.name}"`}
            {form.mode === 'move' && `Move "${form.target.name}"`}
          </h3>
          {form.mode === 'move' ? (
            <label>
              New parent
              <select value={newParent} onChange={(e) => setNewParent(e.target.value)}>
                <option value={ROOT}>(root)</option>
                {moveOptions.map((option) => (
                  <option key={option.id} value={option.id}>
                    {option.label}
                  </option>
                ))}
              </select>
            </label>
          ) : (
            <label>
              Name
              <input value={name} onChange={(e) => setName(e.target.value)} maxLength={200} required autoFocus />
            </label>
          )}
          <div className="form-actions">
            <button type="submit">Save</button>
            <button type="button" onClick={() => setForm(null)}>
              Cancel
            </button>
          </div>
        </form>
      )}

      {loading && <p>Loading…</p>}
      {!loading && tree.length === 0 && <p>No topics yet.</p>}
      <TopicTree
        nodes={tree}
        onAddChild={(node) => open({ mode: 'create', parent: node })}
        onRename={(node) => open({ mode: 'rename', target: node })}
        onMove={(node) => open({ mode: 'move', target: node })}
        onDelete={(node) => void remove(node)}
      />
    </section>
  )
}
