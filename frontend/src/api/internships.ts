import { http } from './http';
import type { PageResult } from './materials';

export interface InternshipItem {
  id: number;
  studentId: number;
  studentName: string;
  studentNo: string;
  batchId: number;
  batchName: string | null;
  teacherId: number | null;
  teacherName: string | null;
  internType: string;
  unitName: string | null;
  unitCreditCode: string | null;
  unitAddress: string | null;
  position: string | null;
  enterpriseMentor: string | null;
  mentorPhone: string | null;
  startDate: string | null;
  endDate: string | null;
  scoreStatus: string;
}

export interface InternshipPayload {
  batchId?: number;
  teacherId?: number | null;
  internType?: string;
  unitName?: string | null;
  unitCreditCode?: string | null;
  unitAddress?: string | null;
  position?: string | null;
  enterpriseMentor?: string | null;
  mentorPhone?: string | null;
  startDate?: string | null;
  endDate?: string | null;
}

export const internshipApi = {
  async list(page = 1, pageSize = 20): Promise<PageResult<InternshipItem>> {
    const response = await http.get('/internships', { params: { page, pageSize } });
    return response.data.data;
  },

  async create(payload: InternshipPayload): Promise<InternshipItem> {
    const response = await http.post('/internships', payload);
    return response.data.data;
  },

  async update(id: number, payload: InternshipPayload): Promise<InternshipItem> {
    const response = await http.put(`/internships/${id}`, payload);
    return response.data.data;
  },
};
