import { http } from './http';
import type { PageResult } from './materials';

export interface DispersedApplicationItem {
  id: number;
  studentId: number;
  studentName: string;
  studentNo: string;
  batchId: number;
  batchCode: string | null;
  unitName: string;
  unitCreditCode: string;
  unitAddress: string;
  position: string;
  enterpriseMentor: string;
  mentorPhone: string;
  parentConsentFileId: number | null;
  teacherStatus: string;
  collegeStatus: string;
  finalStatus: string;
  teacherComment: string | null;
  collegeComment: string | null;
  letterId: number | null;
  letterNo: string | null;
  generateMode: string | null;
  receiveStatus: string | null;
  createdAt: string;
}

export interface DispersedApplicationPayload {
  batchId: number;
  unitName: string;
  unitCreditCode: string;
  unitAddress: string;
  position: string;
  enterpriseMentor: string;
  mentorPhone: string;
  parentConsentFileId: number;
}

export interface DispersedLetterItem {
  id: number;
  applicationId: number;
  letterNo: string;
  generateMode: string;
  fileId: number | null;
  receiveStatus: string;
  receivedAt: string | null;
}

export const dispersedApi = {
  async list(page = 1, pageSize = 20): Promise<PageResult<DispersedApplicationItem>> {
    const response = await http.get('/dispersed-applications', { params: { page, pageSize } });
    return response.data.data;
  },

  async create(payload: DispersedApplicationPayload): Promise<DispersedApplicationItem> {
    const response = await http.post('/dispersed-applications', payload);
    return response.data.data;
  },

  async review(id: number, stage: 'teacher' | 'college', decision: 'APPROVED' | 'REJECTED', comment?: string) {
    const response = await http.post(`/dispersed-applications/${id}/${stage}-review`, { decision, comment });
    return response.data.data;
  },

  async requestLetter(id: number, generateMode: 'ELECTRONIC' | 'PAPER'): Promise<DispersedLetterItem> {
    const response = await http.post(`/dispersed-applications/${id}/letter`, { generateMode });
    return response.data.data;
  },

  async markLetterReceived(letterId: number): Promise<DispersedLetterItem> {
    const response = await http.post(`/dispersed-applications/letters/${letterId}/receive`);
    return response.data.data;
  },
};
