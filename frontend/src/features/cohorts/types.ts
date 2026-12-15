export type CohortMemberRole = 'OWNER' | 'MEMBER';

export interface CohortSummary {
  id: number;
  name: string;
  subjectName: string;
  joinCode: string;
  ownerDisplayName: string;
  memberRole: CohortMemberRole;
  memberCount: number;
  joinedAt: string;
  createdAt: string;
}
