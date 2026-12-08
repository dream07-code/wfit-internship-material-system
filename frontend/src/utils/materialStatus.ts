export type MaterialStatus =
  | 'DRAFT'
  | 'PENDING_TEACHER'
  | 'RETURNED_BY_TEACHER'
  | 'PENDING_COLLEGE'
  | 'RETURNED_BY_COLLEGE'
  | 'PENDING_PAPER_CHECK'
  | 'PAPER_MISMATCH'
  | 'ARCHIVED';

const STATUS_TEXT: Record<MaterialStatus, string> = {
  DRAFT: '草稿',
  PENDING_TEACHER: '待教师审核',
  RETURNED_BY_TEACHER: '教师退回',
  PENDING_COLLEGE: '待学院复核',
  RETURNED_BY_COLLEGE: '学院退回',
  PENDING_PAPER_CHECK: '待纸质核对',
  PAPER_MISMATCH: '纸质不符',
  ARCHIVED: '已归档',
};

const STATUS_TYPE: Record<MaterialStatus, 'info' | 'warning' | 'danger' | 'success'> = {
  DRAFT: 'info',
  PENDING_TEACHER: 'warning',
  RETURNED_BY_TEACHER: 'danger',
  PENDING_COLLEGE: 'warning',
  RETURNED_BY_COLLEGE: 'danger',
  PENDING_PAPER_CHECK: 'warning',
  PAPER_MISMATCH: 'danger',
  ARCHIVED: 'success',
};

export function materialStatusText(status: string): string {
  return STATUS_TEXT[status as MaterialStatus] ?? status;
}

export function materialStatusType(status: string): 'info' | 'warning' | 'danger' | 'success' {
  return STATUS_TYPE[status as MaterialStatus] ?? 'info';
}
