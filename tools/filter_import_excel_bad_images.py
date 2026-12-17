import argparse
import time
from collections import Counter, defaultdict
from concurrent.futures import ThreadPoolExecutor, as_completed
from pathlib import Path

from openpyxl import Workbook, load_workbook
from openpyxl.styles import Alignment, Font, PatternFill

from disable_bad_questions import (
    fetch_image_status,
    image_sources,
    normalize_image_source,
)


FIELD_COLUMNS = {
    "stem": "stem",
    "option_a": "option_a",
    "option_b": "option_b",
    "option_c": "option_c",
    "option_d": "option_d",
}


def as_text(value):
    if value is None:
        return ""
    return str(value)


def load_rows(path):
    workbook = load_workbook(path)
    sheet = workbook[workbook.sheetnames[0]]
    headers = [as_text(sheet.cell(1, col).value).strip() for col in range(1, sheet.max_column + 1)]
    header_index = {name: idx + 1 for idx, name in enumerate(headers)}
    missing = [name for name in FIELD_COLUMNS.values() if name not in header_index]
    if missing:
        raise RuntimeError(f"missing required columns: {', '.join(missing)}")

    rows = []
    for row_no in range(2, sheet.max_row + 1):
        values = [sheet.cell(row_no, col).value for col in range(1, sheet.max_column + 1)]
        if all(value is None or str(value).strip() == "" for value in values):
            continue
        rows.append(
            {
                "row_no": row_no,
                "values": values,
                "fields": {
                    field: as_text(sheet.cell(row_no, header_index[column]).value)
                    for field, column in FIELD_COLUMNS.items()
                },
            }
        )
    return headers, rows


def collect_bad_rows(rows, timeout, workers):
    normalized_urls = set()
    row_images = defaultdict(list)
    for row in rows:
        for field, text in row["fields"].items():
            for src in image_sources(text):
                url, reason = normalize_image_source(src)
                row_images[row["row_no"]].append((field, src, url, reason))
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

    bad_rows = {}
    reason_counts = Counter()
    for row_no, images in row_images.items():
        reasons = []
        for field, src, url, reason in images:
            if reason:
                # Conservative Excel pass: keep rows where the image source cannot be
                # tested directly. Only rows with a concrete fetch failure are removed.
                continue
            if not url:
                continue
            ok, message = url_status.get(url, (False, "not-checked"))
            if not ok:
                reasons.append(
                    {
                        "field": field,
                        "src": src,
                        "normalized_url": url,
                        "reason": f"image-fetch-failed:{message}",
                    }
                )
                reason_counts["image-fetch-failed"] += 1
        if reasons:
            bad_rows[row_no] = reasons
    return bad_rows, reason_counts, len(normalized_urls)


def write_filtered_workbook(headers, rows, bad_rows, output_path):
    workbook = Workbook()
    sheet = workbook.active
    sheet.title = "questions"
    sheet.append(headers)
    for row in rows:
        if row["row_no"] not in bad_rows:
            sheet.append(row["values"])

    for cell in sheet[1]:
        cell.font = Font(bold=True, color="FFFFFF")
        cell.fill = PatternFill("solid", fgColor="2F5597")
        cell.alignment = Alignment(horizontal="center", vertical="center")
    sheet.freeze_panes = "A2"

    widths = {
        "A": 16,
        "B": 14,
        "C": 70,
        "D": 24,
        "E": 16,
        "F": 18,
        "G": 18,
        "H": 42,
        "I": 42,
        "J": 42,
        "K": 42,
        "L": 16,
        "M": 14,
        "N": 28,
    }
    for column, width in widths.items():
        sheet.column_dimensions[column].width = width
    for row in sheet.iter_rows(min_row=2):
        for cell in row:
            cell.alignment = Alignment(vertical="top", wrap_text=True)

    workbook.save(output_path)


def write_report(headers, rows, bad_rows, reason_counts, checked_url_count, report_path):
    workbook = Workbook()
    summary = workbook.active
    summary.title = "summary"
    kept_count = len(rows) - len(bad_rows)
    summary.append(["项目", "数量"])
    summary.append(["原始题目数", len(rows)])
    summary.append(["删除题目数", len(bad_rows)])
    summary.append(["保留题目数", kept_count])
    summary.append(["检查图片 URL 数", checked_url_count])
    for reason, count in reason_counts.items():
        summary.append([reason, count])
    for cell in summary[1]:
        cell.font = Font(bold=True, color="FFFFFF")
        cell.fill = PatternFill("solid", fgColor="2F5597")
    summary.column_dimensions["A"].width = 28
    summary.column_dimensions["B"].width = 18

    detail = workbook.create_sheet("removed_rows")
    detail.append(["excel_row", "question_type", "chapter_code", "stem_preview", "field", "reason", "normalized_url", "original_src"])
    header_index = {name: idx for idx, name in enumerate(headers)}
    row_map = {row["row_no"]: row for row in rows}
    for row_no in sorted(bad_rows):
        row = row_map[row_no]
        values = row["values"]
        question_type = values[header_index.get("question_type", 0)] if "question_type" in header_index else ""
        chapter_code = values[header_index.get("chapter_code", 1)] if "chapter_code" in header_index else ""
        stem = as_text(values[header_index.get("stem", 2)] if "stem" in header_index else "")
        preview = stem.replace("\n", " ")[:220]
        for reason in bad_rows[row_no]:
            detail.append(
                [
                    row_no,
                    question_type,
                    chapter_code,
                    preview,
                    reason["field"],
                    reason["reason"],
                    reason["normalized_url"],
                    reason["src"],
                ]
            )
    for cell in detail[1]:
        cell.font = Font(bold=True, color="FFFFFF")
        cell.fill = PatternFill("solid", fgColor="C00000")
        cell.alignment = Alignment(horizontal="center", vertical="center")
    detail.freeze_panes = "A2"
    for column, width in {
        "A": 12,
        "B": 16,
        "C": 14,
        "D": 70,
        "E": 14,
        "F": 40,
        "G": 80,
        "H": 80,
    }.items():
        detail.column_dimensions[column].width = width
    for row in detail.iter_rows(min_row=2):
        for cell in row:
            cell.alignment = Alignment(vertical="top", wrap_text=True)

    workbook.save(report_path)


def main():
    parser = argparse.ArgumentParser(description="Create an import workbook without rows whose images fail to load.")
    parser.add_argument("--input", required=True)
    parser.add_argument("--output", required=True)
    parser.add_argument("--report", required=True)
    parser.add_argument("--timeout", type=int, default=12)
    parser.add_argument("--workers", type=int, default=8)
    args = parser.parse_args()

    input_path = Path(args.input)
    output_path = Path(args.output)
    report_path = Path(args.report)
    headers, rows = load_rows(input_path)
    bad_rows, reason_counts, checked_url_count = collect_bad_rows(rows, args.timeout, args.workers)
    write_filtered_workbook(headers, rows, bad_rows, output_path)
    write_report(headers, rows, bad_rows, reason_counts, checked_url_count, report_path)
    print(f"input={input_path}")
    print(f"output={output_path}")
    print(f"report={report_path}")
    print(f"original_rows={len(rows)}")
    print(f"removed_rows={len(bad_rows)}")
    print(f"kept_rows={len(rows) - len(bad_rows)}")
    print(f"checked_image_urls={checked_url_count}")
    print(f"reason_counts={dict(reason_counts)}")
    print("removed_excel_rows=" + ",".join(str(row_no) for row_no in sorted(bad_rows)))


if __name__ == "__main__":
    main()
