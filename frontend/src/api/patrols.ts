import { http } from './http';
import type { PageResult } from './materials';

export interface PatrolItem {
  id: number;
  teacherId: number;
  teacherName: string | null;
  studentId: number | null;
  studentName: string | null;
  batchId: number;
  batchCode: string | null;
  patrolAt: string;
  patrolMethod: string;
  patrolPlace: string | null;
  studentPerformance: string | null;
  photoFileId: number | null;
  status: string;
}

export interface PatrolPayload {
  batchId: number;
  studentId?: number | null;
  patrolAt: string;
  patrolMethod: string;
  patrolPlace?: string | null;
  studentPerformance?: string | null;
  photoFileId?: number | null;
}

export const patrolApi = {
  async list(page = 1, pageSize = 20): Promise<PageResult<PatrolItem>> {
    const response = await http.get('/patrols', { params: { page, pageSize } });
    return response.data.data;
  },

  async create(payload: PatrolPayload): Promise<PatrolItem> {
    const response = await http.post('/patrols', payload);
    return response.data.data;
  },
};
