import { http } from './http';
import type { PageResult } from './materials';

export interface DeptItem {
  id: number;
  parentId: number | null;
  deptCode: string;
  deptName: string;
  deptType: string;
  sortOrder: number;
  status: string;
  children?: DeptItem[];
}

export interface UserItem {
  id: number;
  username: string;
  realName: string;
  phone: string | null;
  studentNo: string | null;
  employeeNo: string | null;
  major: string | null;
  className: string | null;
  deptId: number | null;
  deptName: string | null;
  status: string;
  roleCodes: string[];
}

export interface UserPayload {
  username?: string;
  password?: string;
  realName: string;
  phone?: string | null;
  studentNo?: string | null;
  employeeNo?: string | null;
  major?: string | null;
  className?: string | null;
  deptId?: number | null;
  status?: string;
  roleCodes: string[];
}

export interface BatchItem {
  id: number;
  batchCode: string;
  batchName: string;
  academicYear: string;
  semester: string;
  openAt: string | null;
  closeAt: string | null;
  allowLateSubmission: boolean;
  status: string;
  deptId: number | null;
  deptName: string | null;
  ruleConfig: string;
}

export interface BatchPayload {
  batchCode?: string;
  batchName: string;
  academicYear?: string;
  semester?: string;
  openAt: string | null;
  closeAt: string | null;
  allowLateSubmission: boolean;
  status?: string;
  deptId: number | null;
  ruleConfig: string;
}

export interface MaterialTypeItem {
  id: number;
  materialCode: string;
  materialName: string;
  description: string | null;
  applicableInternTypes: string;
  submitterRole: string;
  required: boolean;
  requireCollegeReview: boolean;
  requirePaperCheck: boolean;
  allowedExtensions: string | null;
  maxFileSize: number | null;
  maxFileCount: number | null;
  formSchema: string | null;
  validationRules: string | null;
  templatePath: string | null;
  deadlineAt: string | null;
  sortOrder: number;
  status: string;
}

export type MaterialTypePayload = Omit<MaterialTypeItem, 'id'>;

export interface ReportSummary {
  users: number;
  batches: number;
  materialTypes: number;
  submissions: number;
  archived: number;
  pending: number;
  returned: number;
  statusCounts: Record<string, number>;
}

export const adminApi = {
  async listDepts(): Promise<DeptItem[]> {
    const response = await http.get('/depts');
    return response.data.data;
  },

  async createDept(payload: Omit<DeptItem, 'id' | 'children'>): Promise<DeptItem> {
    const response = await http.post('/depts', payload);
    return response.data.data;
  },

  async updateDept(id: number, payload: Partial<Omit<DeptItem, 'id' | 'children'>>): Promise<DeptItem> {
    const response = await http.put(`/depts/${id}`, payload);
    return response.data.data;
  },

  async listUsers(page = 1, pageSize = 20, keyword = ''): Promise<PageResult<UserItem>> {
    const response = await http.get('/users', { params: { page, pageSize, keyword: keyword || undefined } });
    return response.data.data;
  },

  async createUser(payload: UserPayload): Promise<UserItem> {
    const response = await http.post('/users', payload);
    return response.data.data;
  },

  async updateUser(id: number, payload: UserPayload): Promise<UserItem> {
    const response = await http.put(`/users/${id}`, payload);
    return response.data.data;
  },

  async listBatches(page = 1, pageSize = 20): Promise<PageResult<BatchItem>> {
    const response = await http.get('/batches', { params: { page, pageSize } });
    return response.data.data;
  },

  async createBatch(payload: BatchPayload): Promise<BatchItem> {
    const response = await http.post('/batches', payload);
    return response.data.data;
  },

  async updateBatch(id: number, payload: BatchPayload): Promise<BatchItem> {
    const response = await http.put(`/batches/${id}`, payload);
    return response.data.data;
  },

  async listMaterialTypes(page = 1, pageSize = 50): Promise<PageResult<MaterialTypeItem>> {
    const response = await http.get('/material-types', { params: { page, pageSize } });
    return response.data.data;
  },

  async createMaterialType(payload: MaterialTypePayload): Promise<MaterialTypeItem> {
    const response = await http.post('/material-types', payload);
    return response.data.data;
  },

  async updateMaterialType(id: number, payload: MaterialTypePayload): Promise<MaterialTypeItem> {
    const response = await http.put(`/material-types/${id}`, payload);
    return response.data.data;
  },

  async listAllSubmissions(): Promise<PageResult<import('./materials').SubmissionItem>> {
    const response = await http.get('/submissions', { params: { page: 1, pageSize: 200 } });
    return response.data.data;
  },
};

export function flattenDepts(items: DeptItem[]): DeptItem[] {
  return items.flatMap(item => [item, ...flattenDepts(item.children ?? [])]);
}

export function buildReportSummary(
  users: number,
  batches: number,
  materialTypes: number,
  submissions: import('./materials').SubmissionItem[],
): ReportSummary {
  const statusCounts: Record<string, number> = {};
  for (const submission of submissions) {
    statusCounts[submission.status] = (statusCounts[submission.status] ?? 0) + 1;
  }
  return {
    users,
    batches,
    materialTypes,
    submissions: submissions.length,
    archived: statusCounts.ARCHIVED ?? 0,
    pending: (statusCounts.PENDING_TEACHER ?? 0) + (statusCounts.PENDING_COLLEGE ?? 0) + (statusCounts.PENDING_PAPER_CHECK ?? 0),
    returned: (statusCounts.RETURNED_BY_TEACHER ?? 0) + (statusCounts.RETURNED_BY_COLLEGE ?? 0),
    statusCounts,
  };
}