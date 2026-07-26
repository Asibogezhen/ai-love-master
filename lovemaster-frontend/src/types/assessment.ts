export interface AssessmentReport {
  id: string
  createdAt: string
  totalScore: number
  dimensionScores: Record<string, number>
  analysis: string
  strengths: string[]
  risks: string[]
  suggestions: string[]
  books: string[]
  activities: string[]
  relationshipStage: string
}

export interface AssessmentQuestion {
  id: string
  text: string
  options: { label: string; score: number }[]
}

export interface AssessmentDimension {
  name: string
  questions: AssessmentQuestion[]
}

export interface AssessmentQuestionsResponse {
  dimensions: AssessmentDimension[]
}
