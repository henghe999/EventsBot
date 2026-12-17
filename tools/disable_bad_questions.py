import argparse
import os
import re
import subprocess
import sys
import time
import urllib.error
import urllib.request
from collections import Counter, defaultdict
from concurrent.futures import ThreadPoolExecutor, as_completed
from urllib.parse import urlparse, urlunparse


IMG_RE = re.compile(r"<img\b[^>]*>", re.I)
IMG_SRC_RE = re.compile(r"<img\b[^>]*?src\s*=\s*(?:\"([^\"]*)\"|'([^']*)'|([^\s>]+))", re.I)
USER_AGENT = (
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
    "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/125 Safari/537.36"
)
ALLOWED_EXACT_HOSTS = {"nos.netease.com"}
ALLOWED_HOST_SUFFIXES = (".chaoxing.com", ".nosdn.127.net")


def run_mysql(args, sql):
    env = os.environ.copy()
    if args.password:
        env["MYSQL_PWD"] = args.password
    command = [
        args.mysql,
        f"--host={args.host}",
        f"--port={args.port}",
        f"--user={args.user}",
        "--default-character-set=utf8",
        "--batch",
        "--raw",
        "--skip-column-names",
        args.database,
        "-e",
        sql,
    ]
    result = subprocess.run(
        command,
        env=env,
        text=True,
        encoding="utf-8",
        errors="replace",
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
    )
    if result.returncode != 0:
        raise RuntimeError(result.stderr.strip())
    return result.stdout.splitlines()


def unhex(value):
    if not value or value == "NULL":
        return ""
    return bytes.fromhex(value).decode("utf-8", errors="replace")


def image_sources(value):
    sources = []
    for match in IMG_SRC_RE.finditer(value or ""):
        sources.append(next(item for item in match.groups() if item is not None))
    return sources


def normalize_image_source(src):
    cleaned = (src or "").strip()
    if not cleaned:
        return None, "empty-src"
    marker_index = cleaned.find("#pskt#")
    if marker_index >= 0:
        cleaned = cleaned[:marker_index]
    if re.search(r"/js/editor\d+/", cleaned, re.I):
        return None, None
    if cleaned.startswith("data:image/"):
        return None, None
    if cleaned.startswith("/ananas/latex/"):
        return "https://mooc1.chaoxing.com" + cleaned, None
    if re.match(r"^https?://", cleaned, re.I):
        parsed = urlparse(cleaned)
        if (parsed.hostname or "").lower() == "p.ananas.chaoxing.com" and parsed.scheme == "https":
            parsed = parsed._replace(scheme="http")
        host = (parsed.hostname or "").lower()
        if host in ALLOWED_EXACT_HOSTS or any(host.endswith(suffix) for suffix in ALLOWED_HOST_SUFFIXES):
            return urlunparse(parsed), None
        return None, "disallowed-host:" + host
    return None, "unsupported-src:" + cleaned[:80]


def referer_for(url):
    host = (urlparse(url).hostname or "").lower()
    if host.endswith(".chaoxing.com"):
        return "https://mooc1.chaoxing.com/"
    if host.endswith(".nosdn.127.net") or host == "nos.netease.com":
        return "https://www.163.com/"
    return "https://" + host + "/"


def looks_like_supported_image(data, content_type):
    normalized_type = (content_type or "").lower().split(";", 1)[0].strip()
    if normalized_type.startswith("image/") and normalized_type != "image/svg+xml":
        return True
    return (
        data.startswith(b"\xff\xd8\xff")
        or data.startswith(b"\x89PNG\r\n\x1a\n")
        or data.startswith(b"GIF87a")
        or data.startswith(b"GIF89a")
        or (len(data) >= 12 and data[:4] == b"RIFF" and data[8:12] == b"WEBP")
    )


def fetch_image_status(url, timeout):
    last_error = ""
    for attempt in range(3):
        request = urllib.request.Request(
            url,
            headers={
                "User-Agent": USER_AGENT,
                "Referer": referer_for(url),
            },
        )
        try:
            with urllib.request.urlopen(request, timeout=timeout) as response:
                data = response.read(2048)
                content_type = response.headers.get("Content-Type", "")
                if 200 <= response.status < 300 and looks_like_supported_image(data, content_type):
                    return True, "ok"
                return False, f"not-image status={response.status} content_type={content_type}"
        except urllib.error.HTTPError as exc:
            return False, f"http-error:{exc.code}"
        except Exception as exc:
            last_error = f"{type(exc).__name__}:{str(exc)[:120]}"
            if attempt < 2:
                time.sleep(0.4 * (attempt + 1))
    return False, last_error


def load_questions(args):
    questions = {}
    rows = run_mysql(
        args,
        "SELECT id,question_type,chapter_code,HEX(stem) "
        "FROM questions WHERE status=1 ORDER BY id",
    )
    for row in rows:
        parts = row.split("\t")
        if len(parts) >= 4:
            questions[int(parts[0])] = {
                "type": parts[1],
                "chapter": parts[2],
                "stem": unhex(parts[3]),
                "options": {},
            }
    option_rows = run_mysql(
        args,
        "SELECT q.id,o.option_key,HEX(o.option_text) "
        "FROM questions q JOIN question_options o ON o.question_id=q.id "
        "WHERE q.status=1 ORDER BY q.id,o.sort_order",
    )
    for row in option_rows:
        parts = row.split("\t")
        if len(parts) >= 3 and int(parts[0]) in questions:
            questions[int(parts[0])]["options"][parts[1]] = unhex(parts[2])
    return questions


def collect_bad_questions(questions, timeout, workers):
    normalized_urls = set()
    question_images = defaultdict(list)
    for qid, question in questions.items():
        fields = [("stem", question["stem"])]
        fields.extend((f"option_{key}", value) for key, value in question["options"].items())
        for field, text in fields:
            for src in image_sources(text):
                url, reason = normalize_image_source(src)
                question_images[qid].append((field, src, url, reason))
                if url:
                    normalized_urls.add(url)

    url_status = {}
    with ThreadPoolExecutor(max_workers=workers) as executor:
        futures = {executor.submit(fetch_image_status, url, timeout): url for url in normalized_urls}
        for future in as_completed(futures):
            url_status[futures[future]] = future.result()
    failed_urls = [url for url, (ok, _) in url_status.items() if not ok]
    if failed_urls:
        time.sleep(3)
        for url in failed_urls:
            ok, message = fetch_image_status(url, timeout)
            if not ok:
                time.sleep(0.5)
                ok, message = fetch_image_status(url, timeout)
            url_status[url] = (ok, message)

    bad = {}
    reason_counts = Counter()
    for qid, images in question_images.items():
        reasons = []
        for field, src, url, reason in images:
            if reason:
                reasons.append(f"{field}:{reason}")
                reason_counts[reason.split(":", 1)[0]] += 1
                continue
            if url:
                ok, message = url_status.get(url, (False, "not-checked"))
                if not ok:
                    reasons.append(f"{field}:image-fetch-failed:{message}")
                    reason_counts["image-fetch-failed"] += 1
        if reasons:
            bad[qid] = reasons
    return bad, reason_counts


def disable_questions(args, ids):
    if not ids:
        return 0
    id_list = ",".join(str(item) for item in sorted(ids))
    before = int(run_mysql(args, f"SELECT COUNT(*) FROM questions WHERE status=1 AND id IN ({id_list})")[0])
    run_mysql(args, f"UPDATE questions SET status=0, updated_at=NOW() WHERE status=1 AND id IN ({id_list})")
    after = int(run_mysql(args, f"SELECT COUNT(*) FROM questions WHERE status=1 AND id IN ({id_list})")[0])
    return before - after


def main():
    parser = argparse.ArgumentParser(description="Disable incomplete or image-dependent linear algebra questions.")
    parser.add_argument("--database", required=True)
    parser.add_argument("--host", default="127.0.0.1")
    parser.add_argument("--port", default="3306")
    parser.add_argument("--user", default="root")
    parser.add_argument("--password", default=os.environ.get("MYSQL_PWD", ""))
    parser.add_argument("--mysql", default="mysql")
    parser.add_argument("--apply", action="store_true", help="Actually update questions.status to 0.")
    parser.add_argument("--timeout", type=int, default=12, help="Per-image request timeout in seconds.")
    parser.add_argument("--workers", type=int, default=3, help="Concurrent image checks.")
    args = parser.parse_args()

    questions = load_questions(args)
    bad, reason_counts = collect_bad_questions(questions, args.timeout, args.workers)
    print(f"database={args.database}")
    print(f"enabled_questions={len(questions)}")
    print(f"candidate_count={len(bad)}")
    print(f"reason_counts={dict(reason_counts)}")
    print("candidate_ids=" + ",".join(str(item) for item in sorted(bad)))
    if args.apply:
        print(f"disabled_now={disable_questions(args, bad.keys())}")
    else:
        print("dry_run=true")


if __name__ == "__main__":
    try:
        main()
    except Exception as exc:
        print(str(exc), file=sys.stderr)
        sys.exit(1)
