# WORKER_REGISTRY — Kimlikler ve yetki kayıtları

> Worker kimliği kalıcı marka/model adı değil, belirli bir iş ya da çalışma oturumu kimliğidir. Kaydedilemeyen bilgiler uydurulmaz.

| worker_id | role | task_id | execution_mode | branch/worktree | status | model_or_tool (optional) | capability notes |
|---|---|---|---|---|---|---|---|
| worker-doc-002 | documentation | DOC-GOV-002 | assistant + local artifact generator | none (repo not created) | DONE: template | optional / not required | Plan v2.0 and provider-neutral templates |

## Yeni worker için kayıt şablonu

`worker_id` · `role` · `task_id` · `execution_mode` · `declared_capabilities` · `allowed_paths` · `branch/worktree` · `human_approval` · `status`.
