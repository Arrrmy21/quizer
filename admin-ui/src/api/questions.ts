import { request } from './client'

export interface PageResponse<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface QuestionSummary {
  id: number
  topicId: number
  text: string
  updatedAt: string
}

export interface QuestionOption {
  position: number
  text: string
  correct: boolean
}

export interface Question {
  id: number
  topicId: number
  text: string
  explanation: string
  version: number
  createdAt: string
  updatedAt: string
  options: QuestionOption[]
}

export interface QuestionRequest {
  topicId: number
  text: string
  explanation: string
  options: { text: string; correct: boolean }[]
}

export interface QuestionSearch {
  topicId?: number
  includeDescendants?: boolean
  q?: string
  page?: number
  size?: number
}

const BASE = '/api/admin/questions'

export function searchQuestions(search: QuestionSearch): Promise<PageResponse<QuestionSummary>> {
  const params = new URLSearchParams()
  if (search.topicId !== undefined) {
    params.set('topicId', String(search.topicId))
    params.set('includeDescendants', String(search.includeDescendants ?? false))
  }
  if (search.q) {
    params.set('q', search.q)
  }
  params.set('page', String(search.page ?? 0))
  params.set('size', String(search.size ?? 20))
  return request<PageResponse<QuestionSummary>>('GET', `${BASE}?${params.toString()}`)
}

export function getQuestion(id: number): Promise<Question> {
  return request<Question>('GET', `${BASE}/${id}`)
}

export function createQuestion(body: QuestionRequest): Promise<Question> {
  return request<Question>('POST', BASE, body)
}

export function updateQuestion(id: number, body: QuestionRequest): Promise<Question> {
  return request<Question>('PUT', `${BASE}/${id}`, body)
}

export function deleteQuestion(id: number): Promise<void> {
  return request<void>('DELETE', `${BASE}/${id}`)
}
