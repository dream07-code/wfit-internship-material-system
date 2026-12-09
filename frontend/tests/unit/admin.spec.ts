import { describe, expect, it } from 'vitest';
import { buildReportSummary, flattenDepts, DeptItem } from '../../src/api/admin';

describe('admin module helpers', () => {
  it('flattensDepartmentTree', () => {
    const tree: DeptItem[] = [{
      id: 1,
      parentId: null,
      deptCode: 'ROOT',
      deptName: '学校',
      deptType: 'SCHOOL',
      sortOrder: 0,
      status: 'ACTIVE',
      children: [{
        id: 2,
        parentId: 1,
        deptCode: 'CS',
        deptName: '计算机学院',
        deptType: 'COLLEGE',
        sortOrder: 1,
        status: 'ACTIVE',
      }],
    }];

    expect(flattenDepts(tree).map(item => item.id)).toEqual([1, 2]);
  });

  it('buildsReportSummaryFromSubmissionStatuses', () => {
    const summary = buildReportSummary(4, 2, 7, [
      { status: 'PENDING_TEACHER' },
      { status: 'PENDING_COLLEGE' },
      { status: 'RETURNED_BY_TEACHER' },
      { status: 'ARCHIVED' },
    ] as never[]);

    expect(summary).toMatchObject({
      users: 4,
      batches: 2,
      materialTypes: 7,
      submissions: 4,
      pending: 2,
      returned: 1,
      archived: 1,
    });
  });
});