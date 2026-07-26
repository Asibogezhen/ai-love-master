import client from './client'
import type { AssessmentReport, AssessmentQuestionsResponse } from '@/types/assessment'

export async function getQuestions(): Promise<AssessmentQuestionsResponse> {
  const { data } = await client.get('/love/assessment')
  return data
}

export async function submitAssessment(answers: Record<string, number>): Promise<AssessmentReport> {
  const { data } = await client.post('/love/assessment', { answers })
  return data
}

export async function saveAssessment(answers: Record<string, number>): Promise<AssessmentReport> {
  const { data } = await client.post('/love/assessment/save', { answers })
  return data
}

export async function getReportList(): Promise<AssessmentReport[]> {
  const { data } = await client.get('/love/assessment/list')
  return data
}

export async function getReport(id: string): Promise<AssessmentReport> {
  const { data } = await client.get(`/love/assessment/${id}`)
  return data
}

export async function deleteReport(id: string): Promise<void> {
  await client.delete(`/love/assessment/${id}`)
}
