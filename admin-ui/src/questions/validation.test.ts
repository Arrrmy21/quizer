import { describe, expect, it } from 'vitest'
import { type QuestionDraft, toRequest, validateQuestion } from './validation'

const valid: QuestionDraft = {
  topicId: '1',
  text: 'What is a record?',
  explanation: 'A data carrier.',
  options: [
    { text: 'A', correct: true },
    { text: 'B', correct: false },
    { text: 'C', correct: false },
  ],
}

describe('validateQuestion', () => {
  it('accepts a valid draft', () => {
    expect(validateQuestion(valid)).toEqual({})
  })

  it('requires topic, text and explanation', () => {
    expect(validateQuestion({ ...valid, topicId: '', text: ' ', explanation: '' })).toEqual({
      topicId: 'choose a topic',
      text: 'must not be blank',
      explanation: 'must not be blank',
    })
  })

  it('requires exactly one correct option', () => {
    const none = valid.options.map((o) => ({ ...o, correct: false }))
    const two = valid.options.map((o, i) => ({ ...o, correct: i < 2 }))
    expect(validateQuestion({ ...valid, options: none }).options).toBe('exactly one option must be correct')
    expect(validateQuestion({ ...valid, options: two }).options).toBe('exactly one option must be correct')
  })

  it('requires 3 or 4 options', () => {
    expect(validateQuestion({ ...valid, options: valid.options.slice(0, 2) }).options).toBe('must have 3 or 4 options')
  })

  it('flags blank option text by index', () => {
    const options = [...valid.options]
    options[2] = { text: '  ', correct: false }
    expect(validateQuestion({ ...valid, options })).toEqual({ 'options[2].text': 'must not be blank' })
  })
})

describe('toRequest', () => {
  it('trims fields and converts the topic id', () => {
    expect(toRequest({ ...valid, text: '  Q  ', topicId: '7' })).toMatchObject({ topicId: 7, text: 'Q' })
  })
})
