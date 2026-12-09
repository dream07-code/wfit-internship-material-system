import { describe, expect, it } from 'vitest';
import { materialStatusText, materialStatusType, materialTypeName } from '../../src/utils/materialStatus';

describe('material status', () => {
  it('materialTypeUsesChineseName', () => {
    expect(materialTypeName('INTERNSHIP_MANUAL')).toBe('实习手册');
    expect(materialTypeName('RESEARCH_REPORT')).toBe('调研报告');
    expect(materialTypeName('DISPERSED_LETTER')).toBe('分散实习介绍信');
    expect(materialTypeName('UNKNOWN_CODE')).toBe('UNKNOWN_CODE');
  });

  it('statusTagUsesExpectedLabel', () => {
    expect(materialStatusText('DRAFT')).toBe('草稿');
    expect(materialStatusType('DRAFT')).toBe('default');
    expect(materialStatusText('PENDING_TEACHER')).toBe('待教师审核');
    expect(materialStatusType('PENDING_TEACHER')).toBe('blue');
    expect(materialStatusText('RETURNED_BY_TEACHER')).toBe('教师退回');
    expect(materialStatusType('RETURNED_BY_TEACHER')).toBe('red');
    expect(materialStatusText('PENDING_COLLEGE')).toBe('待学院复核');
    expect(materialStatusType('PENDING_COLLEGE')).toBe('orange');
    expect(materialStatusText('RETURNED_BY_COLLEGE')).toBe('学院退回');
    expect(materialStatusType('RETURNED_BY_COLLEGE')).toBe('red');
    expect(materialStatusText('PENDING_PAPER_CHECK')).toBe('待纸质核对');
    expect(materialStatusType('PENDING_PAPER_CHECK')).toBe('gold');
    expect(materialStatusText('PAPER_MISMATCH')).toBe('纸质不符');
    expect(materialStatusType('PAPER_MISMATCH')).toBe('red');
    expect(materialStatusText('ARCHIVED')).toBe('已归档');
    expect(materialStatusType('ARCHIVED')).toBe('green');
  });
});
