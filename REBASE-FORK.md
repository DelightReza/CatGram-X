# Fork Rebase: CatGram-X onto upstream Telegram-X

Rebase this fork's `main` onto upstream Telegram-X, resolve conflicts, and force-publish to `origin`.

> ⚠️ **Warning:** `git push origin -f` rewrites remote history. Only run this on a fork you own and no one else has based work on.

---

## 1. Fetch upstream (read-only)

```bash
git fetch https://github.com/TGX-Android/Telegram-X
```

This populates `FETCH_HEAD` with upstream's latest commit without touching any local branch.

## 2. Rebase local `main` onto `FETCH_HEAD`

```bash
git rebase FETCH_HEAD
```

Git will replay each CatGram-X commit on top of upstream. If a commit conflicts, the rebase pauses.

## 3. Resolve conflicts

When a conflict stops the rebase:

1. **List conflicted files**
   ```bash
   git ls-files -u
   ```

2. **Edit each conflicted file** and choose the correct side:
   - Keep `HEAD` (upstream 1840) — e.g. Gradle version bump.
   - Keep `theirs` (your CatGram-X commit) — e.g. FOSS build separation that strips proprietary deps.
   - Remove all `<<<<<<<`, `=======`, `>>>>>>>` markers.

3. **Stage the resolved files**
   ```bash
   git add <conflicted-file> ...
   ```

4. **Continue the rebase**
   ```bash
   git rebase --continue
   ```

Repeat until all commits are replayed and the rebase finishes successfully.

## 4. Verify

```bash
git log --oneline -5 main
git status --short --branch
```

Confirm `main` is based on upstream's latest and there are no leftover conflict markers.

## 5. Force-publish to origin

```bash
git push origin -f
```

This overwrites `origin/main` with your rebased local history. Do this only after you've verified the rebase result.

---

## One-shot script (optional)

Save as `rebase-fork.sh`, make it executable (`chmod +x`), and review before running:

```bash
#!/usr/bin/env bash
set -euo pipefail

UPSTREAM_URL="https://github.com/TGX-Android/Telegram-X"

echo "==> Fetching upstream..."
git fetch "$UPSTREAM_URL"

echo "==> Rebasing main onto FETCH_HEAD..."
git rebase FETCH_HEAD

echo "==> Rebase complete. Review the result, then run:"
echo "    git push origin -f"
```

**Note:** This script does not auto-resolve conflicts. If the rebase pauses, resolve conflicts manually (step 3 above), then run `git rebase --continue` before force-pushing.
