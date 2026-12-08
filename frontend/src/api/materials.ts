import { http } from './http';

export interface PageResult<T> {
  items: T[];
  total: number;
  page: number;
  pageSize: number;
}

export interface BatchItem {
  id: number;
  batchCode: string;
  batchName: string;
  status: string;
  openAt: string | null;
  closeAt: string | null;
}

export interface MaterialTypeItem {
  id: number;
  materialCode: string;
  materialName: string;
  submitterRole: string;
}

export interface SubmissionItem {
  id: number;
  batchId: number;
  batchCode: string;
  studentId: number;
  materialTypeId: number;
  materialCode: string;
  contentJson: string;
  status: string;
  currentVersionNo: number;
  attachmentFileIds: string;
  submittedAt: string | null;
  ruleSnapshot: string;
}

export interface SubmissionVersion {
  id: number;
  submissionId: number;
  versionNo: number;
  contentJson: string;
  fileSnapshotJson: string;
  submitterId: number;
  submitterRole: string;
  status: string;
  submittedAt: string;
}

export interface UploadedFile {
  fileId: number;
  fileName: string;
  size: number;
  sha256: string;
}

export interface AuditQueueItem {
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

export interface NoticeItem {
  id: number;
  noticeType: string;
  title: string;
  content: string;
  businessType: string | null;
  businessId: number | null;
  businessUrl: string | null;
  readAt: string | null;
  createTime: string;
}

export interface SubmissionPayload {
  batchId?: number;
  materialTypeId?: number;
  contentJson: string;
  attachmentFileIds: number[];
}

export const materialsApi = {
  async listSubmissions(page = 1, pageSize = 20): Promise<PageResult<SubmissionItem>> {
    const response = await http.get('/submissions', { params: { page, pageSize } });
    return response.data.data;
  },

  async listBatches(page = 1, pageSize = 20): Promise<PageResult<BatchItem>> {
    const response = await http.get('/batches', { params: { page, pageSize } });
    return response.data.data;
  },

  async listMaterialTypes(page = 1, pageSize = 50): Promise<PageResult<MaterialTypeItem>> {
    const response = await http.get('/material-types', { params: { page, pageSize } });
    return response.data.data;
  },

  async createSubmission(payload: SubmissionPayload): Promise<SubmissionItem> {
    const response = await http.post('/submissions', payload);
    return response.data.data;
  },

  async updateDraft(id: number, payload: SubmissionPayload): Promise<SubmissionItem> {
    const response = await http.put(`/submissions/${id}/draft`, payload);
    return response.data.data;
  },

  async submit(id: number, payload: SubmissionPayload): Promise<SubmissionItem> {
    const response = await http.post(`/submissions/${id}/submit`, payload);
    return response.data.data;
  },

  async versions(id: number): Promise<SubmissionVersion[]> {
    const response = await http.get(`/submissions/${id}/versions`);
    return response.data.data;
  },

  async uploadFile(file: File, params: Record<string, string> = {}): Promise<UploadedFile> {
    const formData = new FormData();
    formData.append('file', file);
    const response = await http.post('/files', formData, { params });
    return response.data.data;
  },

  async listAudits(page = 1, pageSize = 20): Promise<PageResult<AuditQueueItem>> {
    const response = await http.get('/audits', { params: { page, pageSize } });
    return response.data.data;
  },

  async approve(submissionId: number, expectedVersion: number, reason?: string): Promise<SubmissionItem> {
    const response = await http.post(`/audits/${submissionId}/approve`, {
      expectedVersion,
      reason: reason ?? null,
    });
    return response.data.data;
  },

  async returnSubmission(submissionId: number, expectedVersion: number, reason: string): Promise<SubmissionItem> {
    const response = await http.post(`/audits/${submissionId}/return`, {
      expectedVersion,
      reason,
    });
    return response.data.data;
  },

  async batchApprove(items: Array<{ submissionId: number; expectedVersion: number }>): Promise<{
    approvedIds: number[];
    failures: Array<{ submissionId: number; reason: string }>;
  }> {
    const response = await http.post('/audits/batch-approve', { items });
    return response.data.data;
  },

  async listNotices(page = 1, pageSize = 20): Promise<PageResult<NoticeItem>> {
    const response = await http.get('/notices', { params: { page, pageSize } });
    return response.data.data;
  },

  async markNoticeRead(id: number): Promise<NoticeItem> {
    const response = await http.post(`/notices/${id}/read`);
    return response.data.data;
  },
};
