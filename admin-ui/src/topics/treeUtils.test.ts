import { describe, expect, it } from 'vitest'
import type { TopicNode } from '../api/topics'
import { findParentId, flattenTopics, subtreeIds } from './treeUtils'

const tree: TopicNode[] = [
  {
    id: 1,
    name: 'Java',
    questionCount: 3,
    children: [
      { id: 2, name: 'Concurrency', questionCount: 2, children: [{ id: 3, name: 'Executors', questionCount: 1, children: [] }] },
    ],
  },
  { id: 4, name: 'Patterns', questionCount: 0, children: [] },
]

describe('treeUtils', () => {
  it('flattens with full paths in depth-first order', () => {
    expect(flattenTopics(tree)).toEqual([
      { id: 1, label: 'Java' },
      { id: 2, label: 'Java / Concurrency' },
      { id: 3, label: 'Java / Concurrency / Executors' },
      { id: 4, label: 'Patterns' },
    ])
  })

  it('collects subtree ids', () => {
    expect([...subtreeIds(tree[0])].sort()).toEqual([1, 2, 3])
  })

  it('finds parent ids', () => {
    expect(findParentId(tree, 3)).toBe(2)
    expect(findParentId(tree, 1)).toBeNull()
    expect(findParentId(tree, 99)).toBeUndefined()
  })
})
