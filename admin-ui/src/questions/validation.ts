import type { QuestionRequest } from '../api/questions'

export const MIN_OPTIONS = 3
export const MAX_OPTIONS = 4

export interface QuestionDraft {
  topicId: string
  text: string
  explanation: string
  options: { text: string; correct: boolean }[]
}

/** Field name (as the backend reports it) → message. */
export type FieldErrors = Record<string, string>

/** Mirrors the backend rules so most mistakes are caught before a round trip. */
export function validateQuestion(draft: QuestionDraft): FieldErrors {
  const errors: FieldErrors = {}
  if (!draft.topicId) {
    errors.topicId = 'choose a topic'
  }
  if (!draft.text.trim()) {
    errors.text = 'must not be blank'
  }
  if (!draft.explanation.trim()) {
    errors.explanation = 'must not be blank'
  }
  if (draft.options.length < MIN_OPTIONS || draft.options.length > MAX_OPTIONS) {
    errors.options = 'must have 3 or 4 options'
  } else if (draft.options.filter((o) => o.correct).length !== 1) {
    errors.options = 'exactly one option must be correct'
  }
  draft.options.forEach((option, index) => {
    if (!option.text.trim()) {
      errors[`options[${index}].text`] = 'must not be blank'
    }
  })
  return errors
}

export function toRequest(draft: QuestionDraft): QuestionRequest {
  return {
    topicId: Number(draft.topicId),
    text: draft.text.trim(),
    explanation: draft.explanation.trim(),
    options: draft.options.map((o) => ({ text: o.text.trim(), correct: o.correct })),
  }
}
