import type { TopicNode } from '../api/topics'

export interface TopicActions {
  onAddChild: (node: TopicNode) => void
  onRename: (node: TopicNode) => void
  onMove: (node: TopicNode) => void
  onDelete: (node: TopicNode) => void
}

interface TopicTreeProps extends TopicActions {
  nodes: TopicNode[]
}

export function TopicTree({ nodes, ...actions }: TopicTreeProps) {
  if (nodes.length === 0) {
    return null
  }
  return (
    <ul className="topic-tree">
      {nodes.map((node) => (
        <li key={node.id}>
          <div className="topic-row">
            <span className="topic-name">{node.name}</span>
            <span className="topic-count" title="Questions including subtopics">
              {node.questionCount}
            </span>
            <span className="topic-actions">
              <button type="button" onClick={() => actions.onAddChild(node)}>
                Add child
              </button>
              <button type="button" onClick={() => actions.onRename(node)}>
                Rename
              </button>
              <button type="button" onClick={() => actions.onMove(node)}>
                Move
              </button>
              <button type="button" className="danger" onClick={() => actions.onDelete(node)}>
                Delete
              </button>
            </span>
          </div>
          <TopicTree nodes={node.children} {...actions} />
        </li>
      ))}
    </ul>
  )
}
