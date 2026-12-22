import Markdown from 'react-markdown'

interface MarkdownPreviewProps {
  source: string
}

/** Renders Markdown as the bot will show it (raw HTML is not rendered). */
export function MarkdownPreview({ source }: MarkdownPreviewProps) {
  if (!source.trim()) {
    return <p className="muted">Nothing to preview</p>
  }
  return (
    <div className="markdown-preview">
      <Markdown>{source}</Markdown>
    </div>
  )
}
