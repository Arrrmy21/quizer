import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from '../api/client'
import * as topicsApi from '../api/topics'
import type { TopicNode } from '../api/topics'
import { TopicsPage } from './TopicsPage'

vi.mock('../api/topics')

const tree: TopicNode[] = [
  {
    id: 1,
    name: 'Java',
    questionCount: 3,
    children: [{ id: 2, name: 'Concurrency', questionCount: 2, children: [] }],
  },
  { id: 3, name: 'Patterns', questionCount: 0, children: [] },
]

function rowOf(name: string) {
  return screen.getByText(name).closest('.topic-row') as HTMLElement
}

describe('TopicsPage', () => {
  beforeEach(() => {
    vi.resetAllMocks()
    vi.mocked(topicsApi.fetchTopicTree).mockResolvedValue(tree)
  })

  it('renders the nested tree with question counts', async () => {
    render(<TopicsPage />)

    expect(await screen.findByText('Concurrency')).toBeInTheDocument()
    expect(within(rowOf('Java')).getByText('3')).toBeInTheDocument()
    expect(within(rowOf('Concurrency')).getByText('2')).toBeInTheDocument()
  })

  it('creates a child topic and reloads', async () => {
    vi.mocked(topicsApi.createTopic).mockResolvedValue({ id: 9, name: 'Streams', parentId: 1 })
    render(<TopicsPage />)
    await screen.findByText('Java')

    await userEvent.click(within(rowOf('Java')).getByRole('button', { name: 'Add child' }))
    await userEvent.type(screen.getByLabelText('Name'), 'Streams')
    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    expect(topicsApi.createTopic).toHaveBeenCalledWith('Streams', 1)
    expect(topicsApi.fetchTopicTree).toHaveBeenCalledTimes(2)
  })

  it('renames keeping the current parent', async () => {
    vi.mocked(topicsApi.updateTopic).mockResolvedValue({ id: 2, name: 'Threads', parentId: 1 })
    render(<TopicsPage />)
    await screen.findByText('Concurrency')

    await userEvent.click(within(rowOf('Concurrency')).getByRole('button', { name: 'Rename' }))
    const input = screen.getByLabelText('Name')
    await userEvent.clear(input)
    await userEvent.type(input, 'Threads')
    await userEvent.click(screen.getByRole('button', { name: 'Save' }))

    expect(topicsApi.updateTopic).toHaveBeenCalledWith(2, 'Threads', 1)
  })

  it('move offers only topics outside the subtree', async () => {
    vi.mocked(topicsApi.updateTopic).mockResolvedValue({ id: 1, name: 'Java', parentId: 3 })
    render(<TopicsPage />)
    await screen.findByText('Java')

    await userEvent.click(within(rowOf('Java')).getByRole('button', { name: 'Move' }))
    const select = screen.getByLabelText('New parent')
    const labels = within(select).getAllByRole('option').map((o) => o.textContent)
    expect(labels).toEqual(['(root)', 'Patterns'])

    await userEvent.selectOptions(select, 'Patterns')
    await userEvent.click(screen.getByRole('button', { name: 'Save' }))
    expect(topicsApi.updateTopic).toHaveBeenCalledWith(1, 'Java', 3)
  })

  it('shows the server error when delete is rejected', async () => {
    vi.spyOn(window, 'confirm').mockReturnValue(true)
    vi.mocked(topicsApi.deleteTopic).mockRejectedValue(new ApiError(409, 'Topic 1 has child topics'))
    render(<TopicsPage />)
    await screen.findByText('Java')

    await userEvent.click(within(rowOf('Java')).getByRole('button', { name: 'Delete' }))

    expect(await screen.findByRole('alert')).toHaveTextContent('Topic 1 has child topics')
  })

  it('does not delete when the confirmation is cancelled', async () => {
    vi.spyOn(window, 'confirm').mockReturnValue(false)
    render(<TopicsPage />)
    await screen.findByText('Java')

    await userEvent.click(within(rowOf('Patterns')).getByRole('button', { name: 'Delete' }))

    expect(topicsApi.deleteTopic).not.toHaveBeenCalled()
  })
})
