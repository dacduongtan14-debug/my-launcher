#!/usr/bin/env bash
# Chạy trong Termux:  bash push.sh [ten-repo]
# Lần đầu: tạo repo GitHub và đẩy code. Lần sau: đẩy phần bạn vừa sửa.
set -euo pipefail
cd "$(dirname "$0")"
REPO="${1:-my-launcher}"

for tool in git gh; do
  command -v "$tool" >/dev/null || pkg install -y "$tool"
done

# Cần quyền "workflow" thì GitHub mới nhận file build
if ! gh auth status -h github.com >/dev/null 2>&1; then
  gh auth login -h github.com -p https -w -s workflow
elif ! gh auth status -h github.com 2>&1 | grep -q workflow; then
  gh auth refresh -h github.com -s workflow
fi
gh auth setup-git

LOGIN="$(gh api user -q .login)"
[ -d .git ] || git init -q -b main
git config user.name "$LOGIN"
git config user.email "$LOGIN@users.noreply.github.com"
git add -A
git diff --cached --quiet || git commit -qm "Cập nhật launcher"

if git remote get-url origin >/dev/null 2>&1; then
  git push -u origin main
else
  gh repo create "$REPO" --public --source=. --remote=origin --push
fi

URL="$(git remote get-url origin)"
URL="${URL%.git}"
echo
echo "Xong. Xem build chạy: $URL/actions"
echo "Tải APK khi build xanh: $URL/releases"
