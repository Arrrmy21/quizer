import { request } from './client'

export interface TopicNode {
  id: number
  name: string
  /** Questions in this topic and all its descendants. */
  questionCount: number
  children: TopicNode[]
}

export interface Topic {
  id: number
  name: string
  parentId: number | null
}

const BASE = '/api/admin/topics'

export function fetchTopicTree(): Promise<TopicNode[]> {
  return request<TopicNode[]>('GET', BASE)
}

export function createTopic(name: string, parentId: number | null): Promise<Topic> {
  return request<Topic>('POST', BASE, { name, parentId })
}

export function updateTopic(id: number, name: string, parentId: number | null): Promise<Topic> {
  return request<Topic>('PUT', `${BASE}/${id}`, { name, parentId })
}

export function deleteTopic(id: number): Promise<void> {
  return request<void>('DELETE', `${BASE}/${id}`)
}
