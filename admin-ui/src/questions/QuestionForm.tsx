import { type FormEvent, useState } from 'react'
import { ApiError, describeError } from '../api/client'
import type { Question, QuestionRequest } from '../api/questions'
import { ErrorBanner } from '../components/ErrorBanner'
import { MarkdownPreview } from '../components/MarkdownPreview'
import type { TopicOption } from '../topics/treeUtils'
import { type FieldErrors, MAX_OPTIONS, MIN_OPTIONS, type QuestionDraft, toRequest, validateQuestion } from './validation'

interface QuestionFormProps {
  topics: TopicOption[]
  initial: Question | null
  defaultTopicId?: number
  onSave: (request: QuestionRequest) => Promise<void>
  onCancel: () => void
}

function initialDraft(initial: Question | null, defaultTopicId?: number): QuestionDraft {
  if (initial) {
    return {
      topicId: String(initial.topicId),
      text: initial.text,
      explanation: initial.explanation,
      options: initial.options.map((o) => ({ text: o.text, correct: o.correct })),
    }
  }
  return {
    topicId: defaultTopicId === undefined ? '' : String(defaultTopicId),
    text: '',
    explanation: '',
    options: Array.from({ length: MIN_OPTIONS }, (_, i) => ({ text: '', correct: i === 0 })),
  }
}

export function QuestionForm({ topics, initial, defaultTopicId, onSave, onCancel }: QuestionFormProps) {
  const [draft, setDraft] = useState<QuestionDraft>(() => initialDraft(initial, defaultTopicId))
  const [errors, setErrors] = useState<FieldErrors>({})
  const [formError, setFormError] = useState<string | null>(null)
  const [saving, setSaving] = useState(false)

  function setOption(index: number, change: Partial<QuestionDraft['options'][number]>) {
    setDraft((d) => ({
      ...d,
      options: d.options.map((o, i) => {
        if (change.correct) {
          return i === index ? { ...o, ...change } : { ...o, correct: false }
        }
        return i === index ? { ...o, ...change } : o
      }),
    }))
  }

  function addOption() {
    setDraft((d) => ({ ...d, options: [...d.options, { text: '', correct: false }] }))
  }

  function removeOption(index: number) {
    setDraft((d) => {
      const options = d.options.filter((_, i) => i !== index)
      if (!options.some((o) => o.correct)) {
        options[0] = { ...options[0], correct: true }
      }
      return { ...d, options }
    })
  }

  async function submit(event: FormEvent) {
    event.preventDefault()
    setFormError(null)
    const found = validateQuestion(draft)
    setErrors(found)
    if (Object.keys(found).length > 0) {
      return
    }
    setSaving(true)
    try {
      await onSave(toRequest(draft))
    } catch (e) {
      if (e instanceof ApiError && e.fieldErrors.length > 0) {
        setErrors(Object.fromEntries(e.fieldErrors.map((f) => [f.field, f.message])))
      } else {
        setFormError(describeError(e))
      }
    } finally {
      setSaving(false)
    }
  }

  return (
    <form className="panel question-form" onSubmit={submit} aria-label="Question form" noValidate>
      <h3>{initial ? `Edit question #${initial.id}` : 'New question'}</h3>
      <ErrorBanner message={formError} onDismiss={() => setFormError(null)} />

      <label>
        Topic
        <select value={draft.topicId} onChange={(e) => setDraft({ ...draft, topicId: e.target.value })}>
          <option value="">Choose a topic…</option>
          {topics.map((t) => (
            <option key={t.id} value={t.id}>
              {t.label}
            </option>
          ))}
        </select>
        <FieldMessage message={errors.topicId} />
      </label>

      <div className="md-field">
        <label>
          Question (Markdown)
          <textarea rows={5} value={draft.text} onChange={(e) => setDraft({ ...draft, text: e.target.value })} />
          <FieldMessage message={errors.text} />
        </label>
        <MarkdownPreview source={draft.text} />
      </div>

      <fieldset>
        <legend>Options (select the correct one)</legend>
        {draft.options.map((option, index) => (
          <div className="option-row" key={index}>
            <input
              type="radio"
              name="correct"
              aria-label={`Option ${index + 1} is correct`}
              checked={option.correct}
              onChange={() => setOption(index, { correct: true })}
            />
            <input
              aria-label={`Option ${index + 1}`}
              value={option.text}
              onChange={(e) => setOption(index, { text: e.target.value })}
            />
            {draft.options.length > MIN_OPTIONS && (
              <button type="button" onClick={() => removeOption(index)} aria-label={`Remove option ${index + 1}`}>
                ×
              </button>
            )}
            <FieldMessage message={errors[`options[${index}].text`]} />
          </div>
        ))}
        {draft.options.length < MAX_OPTIONS && (
          <button type="button" onClick={addOption}>
            Add option
          </button>
        )}
        <FieldMessage message={errors.options} />
      </fieldset>

      <div className="md-field">
        <label>
          Explanation (Markdown)
          <textarea
            rows={6}
            value={draft.explanation}
            onChange={(e) => setDraft({ ...draft, explanation: e.target.value })}
          />
          <FieldMessage message={errors.explanation} />
        </label>
        <MarkdownPreview source={draft.explanation} />
      </div>

      <div className="form-actions">
        <button type="submit" disabled={saving}>
          {saving ? 'Saving…' : 'Save'}
        </button>
        <button type="button" onClick={onCancel}>
          Cancel
        </button>
      </div>
    </form>
  )
}

function FieldMessage({ message }: { message?: string }) {
  return message ? <span className="field-error">{message}</span> : null
}
