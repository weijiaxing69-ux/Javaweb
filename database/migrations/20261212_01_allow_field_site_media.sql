-- Let field observations attach uploaded media to their published plan site.
ALTER TABLE file_relation
  DROP CHECK ck_file_relation_1;

ALTER TABLE file_relation
  ADD CONSTRAINT ck_file_relation_1
  CHECK (target_type IN (
    'EXPERT_APPLICATION',
    'POST_REVISION',
    'ARTICLE',
    'EXPERT_QUESTION',
    'EXPERT_MESSAGE',
    'FLIGHT_RECORD',
    'TASK_SUBMISSION',
    'FIELD_EXECUTION_SITE'
  ));
