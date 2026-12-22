import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import * as questionsApi from '../api/questions'
import * as topicsApi from '../api/topics'
import { QuestionsPage } from './QuestionsPage'

vi.mock('../api/questions')
vi.mock('../api/topics')

function page(content: questionsApi.QuestionSummary[], pageNumber = 0, totalPages = 1) {
  return { content, page: pageNumber, size: 20, totalElements: content.length, totalPages }
}

describe('QuestionsPage', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    vi.mocked(topicsApi.fetchTopicTree).mockResolvedValue([
      { id: 1, name: 'Java', questionCount: 1, children: [] },
    ])
    vi.mocked(questionsApi.searchQuestions).mockResolvedValue(
      page([{ id: 10, topicId: 1, text: 'What is JVM?', updatedAt: '2026-01-01T00:00:00Z' }], 0, 2),
    )
  })

  it('lists questions with topic paths', async () => {
    render(<QuestionsPage />)

    const row = (await screen.findByText('What is JVM?')).closest('tr') as HTMLElement
    expect(await within(row).findByText('Java')).toBeInTheDocument()
  })

  it('applies filters and pages', async () => {
    render(<QuestionsPage />)
    await screen.findByText('What is JVM?')
    await screen.findByRole('option', { name: 'Java' })

    await userEvent.selectOptions(screen.getByLabelText('Topic filter'), 'Java')
    await userEvent.type(screen.getByLabelText('Search text'), 'jvm')
    await userEvent.click(screen.getByRole('button', { name: 'Search' }))
    expect(questionsApi.searchQuestions).toHaveBeenLastCalledWith({
      topicId: 1,
      includeDescendants: true,
      q: 'jvm',
      page: 0,
      size: 20,
    })

    await userEvent.click(screen.getByRole('button', { name: 'Next' }))
    expect(questionsApi.searchQuestions).toHaveBeenLastCalledWith(expect.objectContaining({ page: 1 }))
  })

  it('deletes after confirmation and reloads', async () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true)
    vi.mocked(questionsApi.deleteQuestion).mockResolvedValue(undefined)
    render(<QuestionsPage />)
    await screen.findByText('What is JVM?')

    await userEvent.click(screen.getByRole('button', { name: 'Delete' }))

    expect(questionsApi.deleteQuestion).toHaveBeenCalledWith(10)
    expect(questionsApi.searchQuestions).toHaveBeenCalledTimes(2)
  })

  it('steps back when deleting the last question of the last page', async () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true)
    vi.mocked(questionsApi.deleteQuestion).mockResolvedValue(undefined)
    const first = { id: 10, topicId: 1, text: 'What is JVM?', updatedAt: '2026-01-01T00:00:00Z' }
    const second = { id: 11, topicId: 1, text: 'What is GC?', updatedAt: '2026-01-01T00:00:00Z' }
    vi.mocked(questionsApi.searchQuestions).mockImplementation(async ({ page: requested }) => {
      const deleted = vi.mocked(questionsApi.deleteQuestion).mock.calls.length > 0
      if (requested === 1) {
        return deleted ? page([], 1, 1) : page([second], 1, 2)
      }
      return page([first], 0, deleted ? 1 : 2)
    })
    render(<QuestionsPage />)
    await screen.findByText('What is JVM?')
    await userEvent.click(screen.getByRole('button', { name: 'Next' }))
    await screen.findByText('What is GC?')

    await userEvent.click(screen.getByRole('button', { name: 'Delete' }))

    expect(await screen.findByText('What is JVM?')).toBeInTheDocument()
    expect(questionsApi.searchQuestions).toHaveBeenLastCalledWith(expect.objectContaining({ page: 0 }))
  })

  it('opens the editor with the loaded question', async () => {
    vi.mocked(questionsApi.getQuestion).mockResolvedValue({
      id: 10,
      topicId: 1,
      text: 'What is JVM?',
      explanation: 'A virtual machine.',
      version: 0,
      createdAt: '2026-01-01T00:00:00Z',
      updatedAt: '2026-01-01T00:00:00Z',
      options: [
        { position: 0, text: 'A VM', correct: true },
        { position: 1, text: 'A compiler', correct: false },
        { position: 2, text: 'An IDE', correct: false },
      ],
    })
    render(<QuestionsPage />)
    await screen.findByText('What is JVM?')

    await userEvent.click(screen.getByRole('button', { name: 'Edit' }))

    expect(await screen.findByText('Edit question #10')).toBeInTheDocument()
    expect(screen.getByLabelText('Option 1')).toHaveValue('A VM')
  })
})
