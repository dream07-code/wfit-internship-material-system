import { describe, expect, it } from 'vitest';
import { materialStatusText, materialStatusType } from '../../src/utils/materialStatus';

describe('material status', () => {
  it('statusTagUsesExpectedLabel', () => {
    expect(materialStatusText('DRAFT')).toBe('草稿');
    expect(materialStatusType('DRAFT')).toBe('info');
    expect(materialStatusText('PENDING_TEACHER')).toBe('待教师审核');
    expect(materialStatusType('PENDING_TEACHER')).toBe('warning');
    expect(materialStatusText('RETURNED_BY_TEACHER')).toBe('教师退回');
    expect(materialStatusType('RETURNED_BY_TEACHER')).toBe('danger');
    expect(materialStatusText('PENDING_COLLEGE')).toBe('待学院复核');
    expect(materialStatusType('PENDING_COLLEGE')).toBe('warning');
    expect(materialStatusText('RETURNED_BY_COLLEGE')).toBe('学院退回');
    expect(materialStatusType('RETURNED_BY_COLLEGE')).toBe('danger');
    expect(materialStatusText('PENDING_PAPER_CHECK')).toBe('待纸质核对');
    expect(materialStatusType('PENDING_PAPER_CHECK')).toBe('warning');
    expect(materialStatusText('PAPER_MISMATCH')).toBe('纸质不符');
    expect(materialStatusType('PAPER_MISMATCH')).toBe('danger');
    expect(materialStatusText('ARCHIVED')).toBe('已归档');
    expect(materialStatusType('ARCHIVED')).toBe('success');
  });
});
