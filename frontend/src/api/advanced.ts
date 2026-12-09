import { http } from './http';
import type { PageResult } from './materials';

export interface PaperCheckItem {
  submissionId: number;
  batchId: number;
  batchCode: string;
  studentId: number;
  studentName: string;
  studentNo: string;
  materialTypeId: number;
  materialCode: string;
  contentJson: string;
  status: string;
  expectedVersion: number;
  submittedAt: string | null;
}

export interface ArchiveItem {
  id: number;
  batchId: number;
  batchCode: string;
  studentId: number;
  studentName: string;
  studentNo: string;
  materialTypeId: number;
  materialCode: string;
  versionNo: number;
  status: string;
  archiveNo: string | null;
  archivedAt: string | null;
}

export interface ScoreItem {
  id: number;
  studentId: number;
  studentName: string;
  studentNo: string;
  batchId: number;
  batchName: string | null;
  processScore: number | null;
  materialScore: number | null;
  defenseScore: number | null;
  totalScore: number | null;
  scoreLevel: string | null;
  inputTeacherId: number | null;
  collegeStatus: string;
  schoolStatus: string;
  publishStatus: string;
  collegeComment: string | null;
  schoolComment: string | null;
}

export interface ScoreInputPayload {
  studentId: number;
  batchId: number;
  processScore: number;
  materialScore: number;
  defenseScore: number;
}

export interface AwardRuleItem {
  id: number;
  batchId: number;
  batchCode: string | null;
  awardType: string;
  conditionJson: string;
  quotaJson: string;
  publicityDays: number;
  status: string;
}

export interface AwardApplicationItem {
  id: number;
  awardType: string;
  applicantId: number;
  applicantName: string;
  batchId: number;
  batchCode: string | null;
  reason: string;
  supportFileJson: string | null;
  teacherComment: string | null;
  collegeRank: number | null;
  collegeStatus: string;
  schoolStatus: string;
  publicityStatus: string;
  finalStatus: string;
  objection: string | null;
  objectionResult: string | null;
}

export interface AwardApplicationPayload {
  awardType: string;
  applicantId: number;
  batchId: number;
  reason: string;
  supportFileJson?: string | null;
  teacherComment?: string | null;
}

export interface AwardReviewPayload {
  decision: string;
  rank?: number | null;
  comment?: string | null;
}

export interface AwardPublicityItem {
  id: number;
  batchId: number;
  batchCode: string | null;
  publicityType: string;
  title: string;
  content: string;
  startAt: string;
  endAt: string;
  status: string;
  publishedBy: number | null;
}

export interface ReportSummary {
  users: number;
  batches: number;
  materialTypes: number;
  submissions: number;
  archived: number;
  pending: number;
  returned: number;
  publishedScores: number;
  selectedAwards: number;
  statusCounts: Record<string, number>;
}

export const advancedApi = {
  async listPendingPaperChecks(page = 1, pageSize = 20): Promise<PageResult<PaperCheckItem>> {
    const response = await http.get('/paper-checks', { params: { page, pageSize } });
    return response.data.data;
  },

  async checkPaper(submissionId: number, payload: { expectedVersion: number; checkResult: string; correctionNote?: string }) {
    const response = await http.post(`/paper-checks/${submissionId}/check`, payload);
    return response.data.data;
  },

  async listArchived(page = 1, pageSize = 20, batchId?: number): Promise<PageResult<ArchiveItem>> {
    const response = await http.get('/archive', { params: { page, pageSize, batchId } });
    return response.data.data;
  },

  async downloadArchiveZip(submissionIds: number[]): Promise<Blob> {
    const response = await http.post('/archive/zip', { submissionIds }, { responseType: 'blob' });
    return response.data;
  },

  async listScores(page = 1, pageSize = 20, batchId?: number): Promise<PageResult<ScoreItem>> {
    const response = await http.get('/scores', { params: { page, pageSize, batchId } });
    return response.data.data;
  },

  async inputScore(payload: ScoreInputPayload): Promise<ScoreItem> {
    const response = await http.post('/scores', payload);
    return response.data.data;
  },

  async reviewScore(id: number, stage: 'college' | 'school', payload: AwardReviewPayload): Promise<ScoreItem> {
    const response = await http.post(`/scores/${id}/${stage}-review`, payload);
    return response.data.data;
  },

  async publishScore(id: number): Promise<ScoreItem> {
    const response = await http.post(`/scores/${id}/publish`);
    return response.data.data;
  },

  async listAwardRules(): Promise<AwardRuleItem[]> {
    const response = await http.get('/awards/rules');
    return response.data.data;
  },

  async createAwardRule(payload: Omit<AwardRuleItem, 'id' | 'batchCode'>): Promise<AwardRuleItem> {
    const response = await http.post('/awards/rules', payload);
    return response.data.data;
  },

  async updateAwardRule(id: number, payload: Omit<AwardRuleItem, 'id' | 'batchCode'>): Promise<AwardRuleItem> {
    const response = await http.put(`/awards/rules/${id}`, payload);
    return response.data.data;
  },

  async listAwardApplications(page = 1, pageSize = 20, awardType?: string): Promise<PageResult<AwardApplicationItem>> {
    const response = await http.get('/awards/applications', { params: { page, pageSize, awardType } });
    return response.data.data;
  },

  async createAwardApplication(payload: AwardApplicationPayload): Promise<AwardApplicationItem> {
    const response = await http.post('/awards/applications', payload);
    return response.data.data;
  },

  async reviewAward(id: number, stage: 'college' | 'school', payload: AwardReviewPayload): Promise<AwardApplicationItem> {
    const response = await http.post(`/awards/applications/${id}/${stage}-review`, payload);
    return response.data.data;
  },

  async addObjection(id: number, payload: { objection: string; objectionResult?: string }): Promise<AwardApplicationItem> {
    const response = await http.post(`/awards/applications/${id}/objection`, payload);
    return response.data.data;
  },

  async listAwardPublicity(): Promise<AwardPublicityItem[]> {
    const response = await http.get('/awards/publicity');
    return response.data.data;
  },

  async createAwardPublicity(payload: {
    batchId: number;
    publicityType: string;
    title: string;
    content: string;
    startAt: string;
    endAt: string;
  }): Promise<AwardPublicityItem> {
    const response = await http.post('/awards/publicity', payload);
    return response.data.data;
  },

  async publishAwardPublicity(id: number): Promise<AwardPublicityItem> {
    const response = await http.post(`/awards/publicity/${id}/publish`);
    return response.data.data;
  },

  async reportSummary(): Promise<ReportSummary> {
    const response = await http.get('/reports/summary');
    return response.data.data;
  },

  async exportReport(type: 'summary' | 'submissions' | 'scores' | 'awards'): Promise<Blob> {
    const response = await http.get('/reports/export', { params: { type }, responseType: 'blob' });
    return response.data;
  },
};

export function downloadBlob(blob: Blob, fileName: string): void {
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = fileName;
  link.click();
  URL.revokeObjectURL(url);
}