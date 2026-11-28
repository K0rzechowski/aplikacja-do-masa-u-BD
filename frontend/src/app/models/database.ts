export type DatabaseType = 'RELATIONAL' | 'OBJECT_RELATIONAL' | 'NOSQL';

export interface DatabaseInfo {
  type: DatabaseType;
  label: string;
  available: boolean;
}

export interface DatabaseStatus {
  current: DatabaseType;
  defaultType: DatabaseType;
  databases: DatabaseInfo[];
}
