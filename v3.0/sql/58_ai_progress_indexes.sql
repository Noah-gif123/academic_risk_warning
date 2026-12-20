-- 真实生成进度轮询：按当前用户 + 场景取最新 ai_run，再按 run_id 取步骤。
-- 适用于已有 v3.0 演示库；新快照 snapshot_v3.sql 已包含这些索引。
-- 执行：mysql -uroot -p study_warning_system_v3 < v3.0/sql/58_ai_progress_indexes.sql

ALTER TABLE ai_run
    ADD INDEX idx_ai_run_operator_scene (operator_id, scene, id);

ALTER TABLE ai_run_step
    ADD INDEX idx_ai_run_step_order (run_id, step_no, id);
