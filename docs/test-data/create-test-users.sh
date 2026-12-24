#!/usr/bin/env bash
# Создаёт двух учебных пользователей через API регистрации.
# Пароль не хранится в репозитории: задайте QA_PASSWORD (не короче 6 символов).
#   QA_PASSWORD='<пароль>' BASE_URL=http://localhost:8080 ./create-test-users.sh
set -u
BASE_URL="${BASE_URL:-https://pawinder-server.onrender.com}"
: "${QA_PASSWORD:?Задайте переменную QA_PASSWORD}"

for n in 1 2; do
  code=$(curl -s -o /tmp/qa_reg_$n.txt -w '%{http_code}' -X POST "$BASE_URL/api/auth/register" \
    -H 'Content-Type: application/json' \
    -d "{\"nickname\":\"qa_user$n\",\"email\":\"qa$n@example.test\",\"password\":\"$QA_PASSWORD\"}")
  echo "qa_user$n: HTTP $code  $(cat /tmp/qa_reg_$n.txt)"
done
# 200 — создан; 409 — такой пользователь уже есть (это нормально при повторном запуске).
