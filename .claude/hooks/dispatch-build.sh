#!/usr/bin/env bash
# PostToolUse(Bash) 훅: git push가 성공하면 GitHub Actions의 Build 워크플로(build.yml)를
# 푸시한 브랜치에서 workflow_dispatch로 실행한다 (홈페이지 브랜치 NewSwipe_homepage는 제외). 실패해도 작업을 막지 않는다.
set -u
cmd=$(jq -r '.tool_input.command // ""')
# git push가 들어 있는 명령만 (태그만 푸시하는 경우는 build.yml이 v* 태그로 알아서 돈다)
printf '%s' "$cmd" | grep -Eq '(^|[;&|[:space:]])git([[:space:]]+-C[[:space:]]+[^[:space:]]+)?[[:space:]]+push([[:space:]]|$)' || exit 0
printf '%s' "$cmd" | grep -Eq -- '--tags|--delete|[[:space:]]-d[[:space:]]' && exit 0

cd "${CLAUDE_PROJECT_DIR:-.}" || exit 0
branch=$(git rev-parse --abbrev-ref HEAD 2>/dev/null) || exit 0
[ "$branch" = "HEAD" ] && exit 0
# 홈페이지 브랜치는 앱 빌드와 상관없으므로 푸시해도 Actions를 실행하지 않는다
[ "$branch" = "NewSwipe_homepage" ] && exit 0
repo=$(git remote get-url origin 2>/dev/null | sed -E 's#^.*[:/]([^/]+)/([^/]+)$#\1/\2#; s#\.git$##')
# 원격에 브랜치가 실제로 올라가 있을 때만
git ls-remote --exit-code --heads origin "$branch" >/dev/null 2>&1 || exit 0

if [ -n "${DRY_RUN:-}" ]; then echo "would dispatch build.yml on $repo@$branch"; exit 0; fi
if out=$(gh api -X POST "repos/$repo/actions/workflows/build.yml/dispatches" -f ref="$branch" 2>&1); then
  msg="GitHub Actions Build 워크플로를 $branch 브랜치에서 실행했습니다 (https://github.com/$repo/actions/workflows/build.yml)."
else
  msg="Build 워크플로 실행 요청이 실패했습니다: $out"
fi
jq -n --arg m "$msg" '{systemMessage:$m, hookSpecificOutput:{hookEventName:"PostToolUse", additionalContext:$m}}'
