export type MaterialStatus =
  | 'DRAFT'
  | 'PENDING_TEACHER'
  | 'RETURNED_BY_TEACHER'
  | 'PENDING_COLLEGE'
  | 'RETURNED_BY_COLLEGE'
  | 'PENDING_PAPER_CHECK'
  | 'PAPER_MISMATCH'
  | 'ARCHIVED';

export type MaterialStatusColor =
  | 'default'
  | 'blue'
  | 'red'
  | 'orange'
  | 'gold'
  | 'green';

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

const STATUS_COLOR: Record<MaterialStatus, MaterialStatusColor> = {
  DRAFT: 'default',
  PENDING_TEACHER: 'blue',
  RETURNED_BY_TEACHER: 'red',
  PENDING_COLLEGE: 'orange',
  RETURNED_BY_COLLEGE: 'red',
  PENDING_PAPER_CHECK: 'gold',
  PAPER_MISMATCH: 'red',
  ARCHIVED: 'green',
};

export function materialStatusText(status: string): string {
  return STATUS_TEXT[status as MaterialStatus] ?? status;
}

export function materialStatusType(status: string): MaterialStatusColor {
  return STATUS_COLOR[status as MaterialStatus] ?? 'default';
}
