import type { TopicNode } from '../api/topics'

export interface TopicOption {
  id: number
  /** Full path, e.g. "Java / Concurrency". */
  label: string
}

/** Depth-first list of all topics with their full paths, for pickers. */
export function flattenTopics(nodes: TopicNode[], prefix = ''): TopicOption[] {
  return nodes.flatMap((node) => {
    const label = prefix ? `${prefix} / ${node.name}` : node.name
    return [{ id: node.id, label }, ...flattenTopics(node.children, label)]
  })
}

/** The node's own ID plus all descendant IDs. */
export function subtreeIds(node: TopicNode): Set<number> {
  const ids = new Set<number>([node.id])
  for (const child of node.children) {
    subtreeIds(child).forEach((id) => ids.add(id))
  }
  return ids
}

export function findParentId(nodes: TopicNode[], id: number, parentId: number | null = null): number | null | undefined {
  for (const node of nodes) {
    if (node.id === id) {
      return parentId
    }
    const found = findParentId(node.children, id, node.id)
    if (found !== undefined) {
      return found
    }
  }
  return undefined
}
