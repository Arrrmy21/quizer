import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { ApiError } from '../api/client'
import type { Question } from '../api/questions'
import { QuestionForm } from './QuestionForm'

const topics = [
  { id: 1, label: 'Java' },
  { id: 2, label: 'Java / Concurrency' },
]

async function fillValidForm() {
  await userEvent.selectOptions(screen.getByLabelText('Topic'), 'Java / Concurrency')
  await userEvent.type(screen.getByLabelText('Question (Markdown)'), 'What is `volatile`?')
  await userEvent.type(screen.getByLabelText('Option 1'), 'Visibility')
  await userEvent.type(screen.getByLabelText('Option 2'), 'Atomicity')
  await userEvent.type(screen.getByLabelText('Option 3'), 'Locking')
  await userEvent.type(screen.getByLabelText('Explanation (Markdown)'), 'It guarantees visibility.')
}

describe('QuestionForm', () => {
  it('submits a trimmed request with the selected correct option', async () => {
    const onSave = vi.fn().mockResolvedValue(undefined)
    render(<QuestionForm topics={topics} initial={null} onSave={onSave} onCancel={vi.fn()} />)

    await fillValidForm()
    await userEvent.click(screen.getByLabelText('Option 2 is correct'))
    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    expect(onSave).toHaveBeenCalledWith({
      topicId: 2,
      text: 'What is `volatile`?',
      explanation: 'It guarantees visibility.',
      options: [
        { text: 'Visibility', correct: false },
        { text: 'Atomicity', correct: true },
        { text: 'Locking', correct: false },
      ],
    })
  })

  it('shows client-side errors and does not submit', async () => {
    const onSave = vi.fn()
    render(<QuestionForm topics={topics} initial={null} onSave={onSave} onCancel={vi.fn()} />)

    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    expect(onSave).not.toHaveBeenCalled()
    expect(screen.getByText('choose a topic')).toBeInTheDocument()
    expect(screen.getAllByText('must not be blank').length).toBeGreaterThanOrEqual(2)
  })

  it('allows a fourth option but not a fifth', async () => {
    render(<QuestionForm topics={topics} initial={null} onSave={vi.fn()} onCancel={vi.fn()} />)

    await userEvent.click(screen.getByRole('button', { name: 'Add option' }))

    expect(screen.getByLabelText('Option 4')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Add option' })).not.toBeInTheDocument()
  })

  it('shows server field errors next to the fields', async () => {
    const onSave = vi
      .fn()
      .mockRejectedValue(new ApiError(400, 'Validation failed', [{ field: 'topicId', message: 'topic 2 not found' }]))
    render(<QuestionForm topics={topics} initial={null} onSave={onSave} onCancel={vi.fn()} />)

    await fillValidForm()
    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    expect(await screen.findByText('topic 2 not found')).toBeInTheDocument()
  })

  it('prefills when editing and renders the Markdown preview', () => {
    const question: Question = {
      id: 5,
      topicId: 1,
      text: 'Use **bold**',
      explanation: 'Because',
      version: 3,
      createdAt: '2026-01-01T00:00:00Z',
      updatedAt: '2026-01-01T00:00:00Z',
      options: [
        { position: 0, text: 'A', correct: false },
        { position: 1, text: 'B', correct: true },
        { position: 2, text: 'C', correct: false },
      ],
    }
    render(<QuestionForm topics={topics} initial={question} onSave={vi.fn()} onCancel={vi.fn()} />)

    expect(screen.getByText('Edit question #5')).toBeInTheDocument()
    expect(screen.getByLabelText('Option 2 is correct')).toBeChecked()
    expect(screen.getByText('bold').tagName).toBe('STRONG')
  })
})
