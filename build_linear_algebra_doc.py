# -*- coding: utf-8 -*-
from datetime import date
from pathlib import Path
import math
import zipfile
import xml.etree.ElementTree as ET

from docx import Document
from docx.enum.section import WD_SECTION
from docx.enum.table import WD_CELL_VERTICAL_ALIGNMENT, WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_BREAK
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Inches, Pt, RGBColor


OUT = Path("线性代数自适应刷题网站项目设计文档.docx")

BLUE = RGBColor(46, 116, 181)
DARK_BLUE = RGBColor(31, 77, 120)
NAVY = RGBColor(11, 37, 69)
MUTED = RGBColor(92, 104, 115)
LIGHT_BLUE = "E8EEF5"
LIGHT_GRAY = "F2F4F7"
CALLOUT = "F4F6F9"
BORDER = "C8D2DE"
WHITE = "FFFFFF"


def set_run_font(run, name="Calibri", east_asia="Microsoft YaHei", size=None, color=None, bold=None, italic=None):
    run.font.name = name
    run._element.rPr.rFonts.set(qn("w:ascii"), name)
    run._element.rPr.rFonts.set(qn("w:hAnsi"), name)
    run._element.rPr.rFonts.set(qn("w:eastAsia"), east_asia)
    if size is not None:
        run.font.size = Pt(size)
    if color is not None:
        run.font.color.rgb = color
    if bold is not None:
        run.bold = bold
    if italic is not None:
        run.italic = italic


def style_font(style, name="Calibri", east_asia="Microsoft YaHei", size=None, color=None, bold=None):
    style.font.name = name
    style._element.rPr.rFonts.set(qn("w:ascii"), name)
    style._element.rPr.rFonts.set(qn("w:hAnsi"), name)
    style._element.rPr.rFonts.set(qn("w:eastAsia"), east_asia)
    if size is not None:
        style.font.size = Pt(size)
    if color is not None:
        style.font.color.rgb = color
    if bold is not None:
        style.font.bold = bold


def set_cell_shading(cell, fill):
    tc_pr = cell._tc.get_or_add_tcPr()
    shd = tc_pr.find(qn("w:shd"))
    if shd is None:
        shd = OxmlElement("w:shd")
        tc_pr.append(shd)
    shd.set(qn("w:fill"), fill)


def set_cell_margins(cell, top=80, bottom=80, start=120, end=120):
    tc_pr = cell._tc.get_or_add_tcPr()
    tc_mar = tc_pr.find(qn("w:tcMar"))
    if tc_mar is None:
        tc_mar = OxmlElement("w:tcMar")
        tc_pr.append(tc_mar)
    for m, v in (("top", top), ("bottom", bottom), ("start", start), ("end", end)):
        node = tc_mar.find(qn(f"w:{m}"))
        if node is None:
            node = OxmlElement(f"w:{m}")
            tc_mar.append(node)
        node.set(qn("w:w"), str(v))
        node.set(qn("w:type"), "dxa")


def set_table_borders(table, color=BORDER, size="4"):
    tbl_pr = table._tbl.tblPr
    borders = tbl_pr.find(qn("w:tblBorders"))
    if borders is None:
        borders = OxmlElement("w:tblBorders")
        tbl_pr.append(borders)
    for edge in ("top", "left", "bottom", "right", "insideH", "insideV"):
        tag = f"w:{edge}"
        elem = borders.find(qn(tag))
        if elem is None:
            elem = OxmlElement(tag)
            borders.append(elem)
        elem.set(qn("w:val"), "single")
        elem.set(qn("w:sz"), size)
        elem.set(qn("w:space"), "0")
        elem.set(qn("w:color"), color)


def set_table_width(table, widths):
    table.alignment = WD_TABLE_ALIGNMENT.LEFT
    table.autofit = False
    total = sum(widths)
    tbl = table._tbl
    tbl_pr = tbl.tblPr
    tbl_w = tbl_pr.find(qn("w:tblW"))
    if tbl_w is None:
        tbl_w = OxmlElement("w:tblW")
        tbl_pr.append(tbl_w)
    tbl_w.set(qn("w:w"), str(total))
    tbl_w.set(qn("w:type"), "dxa")

    tbl_ind = tbl_pr.find(qn("w:tblInd"))
    if tbl_ind is None:
        tbl_ind = OxmlElement("w:tblInd")
        tbl_pr.append(tbl_ind)
    tbl_ind.set(qn("w:w"), "120")
    tbl_ind.set(qn("w:type"), "dxa")

    grid = tbl.tblGrid
    if grid is None:
        grid = OxmlElement("w:tblGrid")
        tbl.insert(0, grid)
    for child in list(grid):
        grid.remove(child)
    for w in widths:
        col = OxmlElement("w:gridCol")
        col.set(qn("w:w"), str(w))
        grid.append(col)

    for row in table.rows:
        for idx, cell in enumerate(row.cells):
            if idx >= len(widths):
                continue
            cell.width = Inches(widths[idx] / 1440)
            tc_pr = cell._tc.get_or_add_tcPr()
            tc_w = tc_pr.find(qn("w:tcW"))
            if tc_w is None:
                tc_w = OxmlElement("w:tcW")
                tc_pr.append(tc_w)
            tc_w.set(qn("w:w"), str(widths[idx]))
            tc_w.set(qn("w:type"), "dxa")
            set_cell_margins(cell)
            cell.vertical_alignment = WD_CELL_VERTICAL_ALIGNMENT.CENTER


def set_paragraph_border_bottom(paragraph, color="9DB7D5", size="8", space="6"):
    p_pr = paragraph._p.get_or_add_pPr()
    p_bdr = p_pr.find(qn("w:pBdr"))
    if p_bdr is None:
        p_bdr = OxmlElement("w:pBdr")
        p_pr.append(p_bdr)
    bottom = p_bdr.find(qn("w:bottom"))
    if bottom is None:
        bottom = OxmlElement("w:bottom")
        p_bdr.append(bottom)
    bottom.set(qn("w:val"), "single")
    bottom.set(qn("w:sz"), size)
    bottom.set(qn("w:space"), space)
    bottom.set(qn("w:color"), color)


def add_field(paragraph, field_code):
    fld = OxmlElement("w:fldSimple")
    fld.set(qn("w:instr"), field_code)
    run = OxmlElement("w:r")
    text = OxmlElement("w:t")
    text.text = "1"
    run.append(text)
    fld.append(run)
    paragraph._p.append(fld)


def add_toc_field(doc):
    p = doc.add_paragraph()
    p.paragraph_format.space_after = Pt(8)
    fld = OxmlElement("w:fldSimple")
    fld.set(qn("w:instr"), r'TOC \o "1-3" \h \z \u')
    r = OxmlElement("w:r")
    t = OxmlElement("w:t")
    t.text = "请在 Word 中右键更新目录。"
    r.append(t)
    fld.append(r)
    p._p.append(fld)


def setup_document():
    doc = Document()
    section = doc.sections[0]
    section.page_width = Inches(8.5)
    section.page_height = Inches(11)
    section.top_margin = Inches(1.0)
    section.bottom_margin = Inches(1.0)
    section.left_margin = Inches(1.0)
    section.right_margin = Inches(1.0)
    section.header_distance = Inches(0.492)
    section.footer_distance = Inches(0.492)

    styles = doc.styles
    normal = styles["Normal"]
    style_font(normal, size=11)
    normal.paragraph_format.space_before = Pt(0)
    normal.paragraph_format.space_after = Pt(6)
    normal.paragraph_format.line_spacing = 1.25

    for name, size, color, before, after in [
        ("Heading 1", 16, BLUE, 18, 10),
        ("Heading 2", 13, BLUE, 14, 7),
        ("Heading 3", 12, DARK_BLUE, 10, 5),
    ]:
        style = styles[name]
        style_font(style, size=size, color=color, bold=True)
        style.paragraph_format.space_before = Pt(before)
        style.paragraph_format.space_after = Pt(after)
        style.paragraph_format.keep_with_next = False

    for name in ("List Bullet", "List Number"):
        style = styles[name]
        style_font(style, size=11)
        style.paragraph_format.left_indent = Inches(0.375)
        style.paragraph_format.first_line_indent = Inches(-0.188)
        style.paragraph_format.space_after = Pt(4)
        style.paragraph_format.line_spacing = 1.25

    if "TableBody" not in [s.name for s in styles]:
        table_body = styles.add_style("TableBody", 1)
        style_font(table_body, size=9.3)
        table_body.paragraph_format.space_after = Pt(0)
        table_body.paragraph_format.line_spacing = 1.12

    if "TableHead" not in [s.name for s in styles]:
        table_head = styles.add_style("TableHead", 1)
        style_font(table_head, size=9.3, bold=True, color=NAVY)
        table_head.paragraph_format.space_after = Pt(0)
        table_head.paragraph_format.line_spacing = 1.1

    if "CodeLine" not in [s.name for s in styles]:
        code = styles.add_style("CodeLine", 1)
        style_font(code, name="Consolas", east_asia="Microsoft YaHei", size=9.5, color=RGBColor(40, 48, 56))
        code.paragraph_format.space_after = Pt(3)
        code.paragraph_format.line_spacing = 1.1

    if "Callout" not in [s.name for s in styles]:
        callout = styles.add_style("Callout", 1)
        style_font(callout, size=10.5, color=NAVY)
        callout.paragraph_format.space_before = Pt(4)
        callout.paragraph_format.space_after = Pt(6)
        callout.paragraph_format.left_indent = Inches(0.12)
        callout.paragraph_format.right_indent = Inches(0.12)

    return doc


def add_run_text(paragraph, text, bold=False, italic=False, color=None, size=None):
    run = paragraph.add_run(text)
    set_run_font(run, size=size, color=color, bold=bold, italic=italic)
    return run


def add_para(doc, text="", style=None, bold_prefix=None):
    p = doc.add_paragraph(style=style)
    if bold_prefix and text.startswith(bold_prefix):
        add_run_text(p, bold_prefix, bold=True)
        add_run_text(p, text[len(bold_prefix):])
    else:
        add_run_text(p, text)
    return p


def add_bullets(doc, items):
    for item in items:
        p = doc.add_paragraph(style="List Bullet")
        add_run_text(p, item)


def add_numbers(doc, items):
    for item in items:
        p = doc.add_paragraph(style="List Number")
        add_run_text(p, item)


def add_table(doc, headers, rows, widths=None, header_fill=LIGHT_BLUE, font_size=9.2):
    table = doc.add_table(rows=1, cols=len(headers))
    hdr = table.rows[0].cells
    for i, h in enumerate(headers):
        set_cell_shading(hdr[i], header_fill)
        p = hdr[i].paragraphs[0]
        p.style = "TableHead"
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        add_run_text(p, str(h), bold=True, color=NAVY, size=font_size)
    for row in rows:
        cells = table.add_row().cells
        for i, val in enumerate(row):
            p = cells[i].paragraphs[0]
            p.style = "TableBody"
            text = "" if val is None else str(val)
            add_run_text(p, text, size=font_size)
    if widths is None:
        widths = [9360 // len(headers)] * len(headers)
        widths[-1] = 9360 - sum(widths[:-1])
    set_table_width(table, widths)
    set_table_borders(table)
    for row in table.rows:
        for cell in row.cells:
            set_cell_margins(cell)
            for p in cell.paragraphs:
                p.paragraph_format.space_after = Pt(0)
    doc.add_paragraph().paragraph_format.space_after = Pt(3)
    return table


def add_label_detail(doc, rows):
    return add_table(doc, ["项目", "说明"], rows, widths=[1800, 7560], header_fill=LIGHT_GRAY, font_size=9.5)


def add_callout(doc, title, body):
    table = doc.add_table(rows=1, cols=1)
    cell = table.cell(0, 0)
    set_cell_shading(cell, CALLOUT)
    p = cell.paragraphs[0]
    p.style = "Callout"
    add_run_text(p, f"{title}：", bold=True, color=NAVY)
    add_run_text(p, body)
    set_table_width(table, [9360])
    set_table_borders(table, color="D7DEE8", size="4")
    doc.add_paragraph().paragraph_format.space_after = Pt(2)
    return table


def add_page_break(doc):
    doc.add_paragraph().add_run().add_break(WD_BREAK.PAGE)


def section_title(doc, title, subtitle=None):
    p = doc.add_paragraph(style="Heading 1")
    p.paragraph_format.keep_with_next = False
    p.paragraph_format.keep_together = False
    add_run_text(p, title, bold=True, color=BLUE)
    if subtitle:
        sub = doc.add_paragraph()
        sub.paragraph_format.space_after = Pt(8)
        add_run_text(sub, subtitle, color=MUTED, italic=True)


def h2(doc, title):
    p = doc.add_paragraph(style="Heading 2")
    p.paragraph_format.keep_with_next = False
    p.paragraph_format.keep_together = False
    add_run_text(p, title, bold=True, color=BLUE)


def h3(doc, title):
    p = doc.add_paragraph(style="Heading 3")
    p.paragraph_format.keep_with_next = False
    p.paragraph_format.keep_together = False
    add_run_text(p, title, bold=True, color=DARK_BLUE)


def cover(doc):
    section = doc.sections[0]
    section.different_first_page_header_footer = True
    hdr = section.header
    hdr_p = hdr.paragraphs[0]
    hdr_p.alignment = WD_ALIGN_PARAGRAPH.RIGHT
    add_run_text(hdr_p, "Project Design Document", color=MUTED, size=9)
    ftr = section.footer
    fp = ftr.paragraphs[0]
    fp.alignment = WD_ALIGN_PARAGRAPH.CENTER
    add_run_text(fp, "线性代数自适应刷题网站 | 开发交付文档 | ")
    add_field(fp, "PAGE")

    doc.add_paragraph().paragraph_format.space_after = Pt(18)
    p = doc.add_paragraph()
    p.paragraph_format.space_after = Pt(4)
    add_run_text(p, "项目设计文档", bold=True, color=BLUE, size=13)
    title = doc.add_paragraph()
    title.paragraph_format.space_after = Pt(6)
    add_run_text(title, "线性代数自适应刷题网站", bold=True, color=NAVY, size=28)
    subtitle = doc.add_paragraph()
    subtitle.paragraph_format.space_after = Pt(18)
    add_run_text(subtitle, "Vue3 + SpringBoot + MySQL 5.5 + Redis 开发交付说明", color=MUTED, size=14)

    meta = [
        ("文档版本", "V1.0"),
        ("文档类型", "开发交付项目设计说明"),
        ("适用对象", "前端开发、后端开发、测试、项目管理、教师管理员"),
        ("生成日期", date.today().strftime("%Y-%m-%d")),
        ("核心范围", "学生刷题、教师后台、题库导入、rating 排名、自适应选题"),
        ("技术栈", "Vue3 + Vite + JavaScript；SpringBoot + MyBatis/JDBC；MySQL 5.5；Redis"),
    ]
    add_label_detail(doc, meta)
    rule = doc.add_paragraph()
    set_paragraph_border_bottom(rule)
    add_callout(
        doc,
        "交付定位",
        "本文档不是概念简介，而是可直接指导开发拆分、接口实现、数据库建表、评分算法实现与测试验收的详细设计文档。"
    )
    add_page_break(doc)


def doc_control(doc):
    section_title(doc, "0. 文档控制")
    h2(doc, "0.1 版本记录")
    add_table(doc, ["版本", "日期", "作者/角色", "变更说明"], [
        ("V1.0", date.today().strftime("%Y-%m-%d"), "项目设计", "建立开发交付版需求、架构、接口、数据库与规范。"),
    ], widths=[1200, 1700, 1800, 4660])
    h2(doc, "0.2 阅读说明")
    add_bullets(doc, [
        "产品负责人重点阅读业务流程、角色权限、评分规则和验收标准。",
        "前端开发重点阅读页面规格、API 请求约定、状态管理和异常处理。",
        "后端开发重点阅读接口定义、数据库设计、Redis 键设计、评分算法和安全策略。",
        "测试人员重点阅读做题流程、导入流程、边界条件、接口错误码和验收用例。",
    ])
    h2(doc, "0.3 文档目录")
    add_toc_field(doc)
    add_page_break(doc)


def overview(doc):
    section_title(doc, "1. 项目概述")
    add_para(doc, "线性代数自适应刷题网站面向学生、教师和管理员三类用户。学生通过注册登录进入前台，查看账户设置、排行榜并开始做题；教师通过后台管理题库、班级学生和学生 rating 详情；管理员负责教师账号、班级和系统配置。系统以 20 题为一个完整刷题场次，通过题目难度与学生表现动态调整下一题难度，最终把过程表现转换为长期 rating。")
    add_callout(doc, "核心目标", "让学生在有限题量内获得符合当前能力的题目，教师能看到学生长期能力变化和单场过程表现，平台能用可解释的评分规则维持公平排行榜。")
    h2(doc, "1.1 建设目标")
    add_table(doc, ["目标", "说明", "验收表现"], [
        ("学生可刷题", "学生完成注册、登录、进入做题、提交答案、查看结果。", "一场 20 题可完整结束，并保存每题记录。"),
        ("教师可管理", "教师进入后台，导入题目，查看班级学生与 rating 详情。", "Excel 导入成功后题目可被选题系统调用。"),
        ("自适应推题", "系统根据初始 rating 和过程中表现逐题选择难度合适题目。", "表现好时题目难度上升，表现差时难度回落。"),
        ("排行榜公平", "主榜按当前 rating 排序，单次分作为详情追踪。", "同分有稳定排序，榜单缓存可刷新。"),
        ("可开发可测试", "接口、表结构、评分公式和错误码清晰。", "开发无需二次设计核心规则。"),
    ], widths=[1600, 4500, 3260])
    h2(doc, "1.2 第一版范围")
    add_table(doc, ["范围项", "包含内容", "暂不包含"], [
        ("账号", "学生注册、学生登录、教师登录、管理员登录、JWT + Redis 登录态。", "短信登录、第三方登录、复杂审核流。"),
        ("做题", "选择题、填空题、20 题场次、逐题动态选题、自动计分。", "主观题、证明题、拍照识别、错题讲解生成。"),
        ("题库", "Excel 批量导入、章节分类、难度参数、答案配置。", "在线复杂编辑器、LaTeX 可视化编辑器。"),
        ("后台", "题目导入、题目列表、班级学生、rating 详情。", "多校区组织树、复杂教务系统集成。"),
        ("排行", "全站榜、班级榜、学生详情榜单字段。", "赛季、奖章、社交分享。"),
    ], widths=[1500, 5000, 2860])
    h2(doc, "1.3 关键术语")
    add_table(doc, ["术语", "定义"], [
        ("rating", "学生长期能力评分，排行榜主排序字段，场次结束后更新。"),
        ("内部做题分", "单场 20 题按单题得分、题目难度和期望表现计算得到的过程分。"),
        ("题目难度参数", "题库中每题的能力刻度，供 IRT 期望正确率和自适应选题使用。"),
        ("期望正确率", "根据学生当前能力与题目难度计算出的预测答对概率。"),
        ("动态选题", "每答完一题后，结合当前表现重新选择下一题。"),
        ("场次", "一次从开始做题到完成 20 题或异常终止的完整答题过程。"),
    ], widths=[1900, 7460])
    add_page_break(doc)


def roles_permissions(doc):
    section_title(doc, "2. 角色、权限与账号体系")
    add_para(doc, "系统采用学生、教师、管理员三角色。学生账号允许自助注册，教师账号由管理员创建或预置，管理员账号由系统初始化。后端所有接口按角色进行访问控制，前端按登录用户角色展示不同入口。")
    h2(doc, "2.1 角色权限矩阵")
    add_table(doc, ["功能", "学生", "教师", "管理员", "说明"], [
        ("注册", "允许", "不允许", "不允许", "学生自助注册，教师由管理员创建。"),
        ("登录", "允许", "允许", "允许", "统一登录接口，按角色返回首页路由。"),
        ("账户设置", "允许", "允许", "允许", "修改昵称、密码、基础资料。"),
        ("开始做题", "允许", "不允许", "不允许", "教师和管理员不参与学生排行榜。"),
        ("查看排行榜", "允许", "允许", "允许", "学生看公开榜，教师可看班级榜。"),
        ("题目导入", "不允许", "允许", "允许", "教师导入自己可管理题库，管理员可全局导入。"),
        ("学生设置", "不允许", "允许", "允许", "教师管理本班学生，管理员可全局管理。"),
        ("rating 详情", "本人", "本班", "全局", "控制数据可见范围。"),
        ("教师账号管理", "不允许", "不允许", "允许", "管理员创建、禁用、重置教师密码。"),
        ("系统配置", "不允许", "不允许", "允许", "包括 K 值、题目候选窗口等参数。"),
    ], widths=[1700, 1100, 1100, 1100, 4360])
    h2(doc, "2.2 账号生命周期")
    add_numbers(doc, [
        "学生填写用户名、密码、昵称、班级邀请码或班级选择项。",
        "系统校验用户名唯一、密码强度、班级有效性，并创建 users 与 student_profiles 记录。",
        "教师账号由管理员创建，默认状态为 ENABLED，首次登录后要求修改初始密码。",
        "账号被禁用后不能登录；已登录 token 在 Redis 中加入黑名单或删除会话键。",
        "重置密码只影响登录凭据，不清除历史场次、rating 和排行榜记录。",
    ])
    h2(doc, "2.3 权限实现要求")
    add_bullets(doc, [
        "后端使用统一鉴权过滤器解析 JWT，并从 Redis 校验会话是否仍有效。",
        "接口层使用角色注解或统一权限拦截逻辑，禁止仅依赖前端菜单隐藏。",
        "教师访问学生详情时必须校验学生是否属于教师管理班级。",
        "管理员操作教师、班级和全局配置时写入 audit_logs。",
        "用户密码使用 BCrypt 或同等级哈希算法保存，禁止明文或可逆加密。",
    ])
    add_page_break(doc)


def business_flows(doc):
    section_title(doc, "3. 业务流程设计")
    h2(doc, "3.1 学生前台主流程")
    add_table(doc, ["步骤", "页面/接口", "系统行为", "异常处理"], [
        ("1", "注册页 /auth/register", "创建学生账号，绑定班级，初始化 rating=1000。", "用户名重复、班级无效、密码弱时返回明确错误。"),
        ("2", "登录页 /auth/login", "返回 accessToken、用户资料和默认路由。", "账号禁用或密码错误时记录失败次数。"),
        ("3", "首页 /student/home", "展示账户设置入口、排行榜入口、开始做题按钮和最近场次。", "未登录跳回登录页。"),
        ("4", "开始做题 /quiz/start", "创建 quiz_session，选择第 1 题。", "题库不足时提示教师补充题库。"),
        ("5", "提交答案 /quiz/{id}/answer", "判题、计分、记录用时、返回下一题或结果。", "重复提交、场次过期、题目不匹配时拒绝。"),
        ("6", "结果页 /quiz/{id}/result", "展示总分、内部做题分、rating 变化、错题摘要。", "未完成场次只显示已答题记录。"),
        ("7", "排行榜 /leaderboard", "按 rating 展示全站榜或班级榜。", "缓存失效时从数据库重建。"),
    ], widths=[700, 2100, 4000, 3060], font_size=8.8)
    h2(doc, "3.2 逐题动态做题流程图")
    add_table(doc, ["节点", "输入", "处理", "输出"], [
        ("开始场次", "studentId、当前 rating", "创建场次，读取系统参数和可用题库。", "sessionId"),
        ("选题", "能力估计、已答题目、章节覆盖记录", "计算候选题期望正确率，按目标区间和权重抽题。", "questionSnapshot"),
        ("作答", "答案、提交时间", "归一化答案，选择题精确匹配，填空题容差匹配。", "isCorrect"),
        ("单题计分", "isCorrect、用时秒数", "答错 0 分；答对按 75 + timeScore。", "rawScore"),
        ("过程分更新", "rawScore、题目难度、期望正确率", "按难度权重和期望差值累加 internalScore。", "abilityEstimate"),
        ("结束判断", "已答题数", "不足 20 题继续选题，满 20 题结算。", "nextQuestion 或 result"),
        ("rating 更新", "场次 internalScore、期望分", "按 Elo 风格公式更新学生 rating。", "ratingDelta"),
    ], widths=[1500, 2300, 4200, 1360])
    h2(doc, "3.3 教师后台题库导入流程")
    add_numbers(doc, [
        "教师进入后台，选择题库导入，上传 Excel 文件。",
        "后端校验文件扩展名、大小、表头、必填字段、题型和难度参数范围。",
        "系统逐行解析题干、题型、章节、选项、标准答案、容差、难度参数。",
        "校验通过的行写入 questions、question_options、question_answer_keys。",
        "导入批次写入 question_import_batches，失败行返回行号、字段和错误原因。",
        "导入成功后题目状态默认为 ENABLED，可立即进入选题池。",
    ])
    h2(doc, "3.4 教师查看学生 rating 详情流程")
    add_table(doc, ["步骤", "说明"], [
        ("选择班级", "教师进入学生管理页，默认展示自己负责班级。"),
        ("筛选学生", "支持按姓名、用户名、rating 区间、最近答题时间筛选。"),
        ("查看详情", "展示当前 rating、历史曲线数据、最近场次、错题章节和平均用时。"),
        ("调整学生信息", "教师可调整班级归属、启用/禁用学生、重置学生密码。"),
        ("审计记录", "涉及账号状态和 rating 人工修正的动作必须写审计日志。"),
    ], widths=[1800, 7560])
    add_page_break(doc)


def scoring(doc):
    section_title(doc, "4. 评分、rating 与自适应选题")
    add_para(doc, "评分分为两层：单题展示分用于学生结果页，内部做题分用于评价本场表现，长期 rating 用于排行榜和下一场起始能力。系统第一版采用混合简化 Elo/IRT，既保留教育测量中的难度适配，又保持实现和解释成本可控。")
    h2(doc, "4.1 单题得分")
    add_table(doc, ["条件", "时间分", "单题总分"], [
        ("答错", "0", "0"),
        ("答对且 t <= 60 秒", "25", "100"),
        ("答对且 60 < t <= 240 秒", "25 * (240 - t) / 180", "75 + 时间分"),
        ("答对且 t > 240 秒", "0", "75"),
    ], widths=[2700, 3000, 3660])
    add_para(doc, "其中 t 为学生从收到题目到提交答案的秒数。前端显示倒计时和用时，后端以服务端时间为准，防止客户端篡改。")
    h2(doc, "4.2 题目难度参数")
    add_table(doc, ["字段", "说明", "建议范围"], [
        ("difficulty_level", "展示用难度等级，1 到 5。", "1=基础，5=挑战"),
        ("difficulty_theta", "IRT 计算用难度参数 b。", "-3.0 到 3.0"),
        ("difficulty_weight", "内部做题分难度权重。", "0.80 到 1.40"),
        ("chapter_code", "标准线代章节代码。", "DET、MAT、LES、VEC、EIG、QUAD"),
    ], widths=[2300, 5200, 1860])
    h2(doc, "4.3 IRT 期望正确率")
    add_para(doc, "将学生 rating 映射为能力值 theta，再与题目难度 b 计算期望正确率。第一版使用一参数 Logistic 模型，避免题库初期难以标定区分度。")
    for line in [
        "theta = (rating - 1000) / 200",
        "p = 1 / (1 + exp(-(theta - difficulty_theta)))",
        "推荐候选题目标 p 区间：0.45 <= p <= 0.75",
        "若候选题不足，则放宽到 0.35 <= p <= 0.85，再按章节覆盖和难度权重抽题。",
    ]:
        add_para(doc, line, style="CodeLine")
    h2(doc, "4.4 内部做题分")
    add_para(doc, "内部做题分不是简单总分，而是把“题目是否符合能力预期”和“题目难度”纳入计算。这样答对高难题会带来更高能力证据，答对过低难度题不会过度提高 rating。")
    for line in [
        "normalizedScore = rawScore / 100",
        "evidence = normalizedScore - expectedProbability",
        "itemAbilityGain = evidence * difficulty_weight * 100",
        "sessionInternalScore = sum(itemAbilityGain) + rawTotalScore / 20",
    ]:
        add_para(doc, line, style="CodeLine")
    add_callout(doc, "解释", "rawTotalScore / 20 把单题展示分折算到 0 到 100 的稳定区间，sum(itemAbilityGain) 表示超出或低于系统预期的能力证据。")
    h2(doc, "4.5 Elo 风格 rating 更新")
    add_para(doc, "场次结束后更新长期 rating。为避免学生通过大量刷题快速冲榜，K 值按答题场次数逐步衰减，且单场 rating 变化设置上下限。")
    for line in [
        "sessionActual = clamp(sessionInternalScore / 100, 0, 1)",
        "sessionExpected = average(expectedProbability of 20 items)",
        "K = 40 if completedSessions < 10 else 28 if completedSessions < 50 else 18",
        "ratingDelta = clamp(K * (sessionActual - sessionExpected), -35, 35)",
        "newRating = oldRating + ratingDelta",
    ]:
        add_para(doc, line, style="CodeLine")
    h2(doc, "4.6 动态选题规则")
    add_table(doc, ["规则", "实现要求"], [
        ("去重", "同一场次不能重复出现同一题。"),
        ("章节覆盖", "20 题中尽量覆盖多个章节，连续 3 题不应来自同一章节。"),
        ("难度区间", "优先选择期望正确率 0.45 到 0.75 的题。"),
        ("表现上调", "连续答对且平均用时短时，提高下一题目标难度。"),
        ("表现下调", "连续答错或超时答对时，降低下一题目标难度。"),
        ("题库不足", "候选不足时放宽难度区间，并返回后台题库不足提示日志。"),
    ], widths=[2000, 7360])
    h2(doc, "4.7 边界案例")
    add_table(doc, ["场景", "处理"], [
        ("学生中途刷新页面", "通过 sessionId 恢复当前题；若已提交则显示下一题或结果。"),
        ("重复提交同一题", "只接受第一份有效提交，后续返回重复提交错误。"),
        ("提交时间异常", "后端以题目发放时间和提交时间计算，负值或极大值按异常处理。"),
        ("题库全是低难题", "允许完成场次，但 rating 增长会因 expectedProbability 高而受限。"),
        ("题库全是高难题", "允许降级目标区间并记录题库分布告警。"),
    ], widths=[2500, 6860])
    add_page_break(doc)


def architecture(doc):
    section_title(doc, "5. 技术架构")
    h2(doc, "5.1 总体架构")
    add_table(doc, ["层级", "组成", "职责"], [
        ("前端层", "Vue3 + Vite + JavaScript", "页面渲染、路由控制、表单校验、答题交互、API 调用。"),
        ("网关/鉴权", "SpringBoot Filter + JWT + Redis", "解析 token、校验登录态、角色权限控制、退出登录。"),
        ("业务服务层", "SpringBoot Service", "注册登录、选题、判题、计分、rating 更新、题库导入。"),
        ("持久层", "MyBatis/JDBC + MySQL 5.5", "存储用户、题库、场次、答题、rating 历史和审计日志。"),
        ("缓存层", "Redis", "登录态、排行榜缓存、验证码、短期幂等锁、热点配置。"),
        ("文件处理", "Apache POI 或等价 Excel 解析库", "解析教师上传的题库 Excel，生成导入结果。"),
    ], widths=[1600, 2700, 5060])
    h2(doc, "5.2 后端模块划分")
    add_table(doc, ["模块", "职责", "关键类建议"], [
        ("auth", "注册、登录、退出、刷新个人资料。", "AuthController、AuthService、JwtTokenService"),
        ("student", "学生首页、账户设置、个人场次记录。", "StudentController、StudentService"),
        ("quiz", "开始场次、取题、提交答案、结算。", "QuizController、QuizSessionService、ScoringService"),
        ("question", "题目管理、Excel 导入、题目启停。", "QuestionController、QuestionImportService"),
        ("leaderboard", "全站榜、班级榜、排行缓存。", "LeaderboardController、LeaderboardService"),
        ("teacher", "班级学生管理、rating 详情。", "TeacherController、StudentRatingService"),
        ("admin", "教师账号、班级、系统配置。", "AdminController、SystemConfigService"),
        ("common", "异常、响应、分页、审计、工具。", "GlobalExceptionHandler、ApiResponse、AuditService"),
    ], widths=[1600, 3900, 3860])
    h2(doc, "5.3 数据流说明")
    add_numbers(doc, [
        "前端登录后保存 accessToken，并把 token 放入 Authorization: Bearer 请求头。",
        "后端过滤器解析 token，读取 Redis 会话键确认 token 未过期、未退出。",
        "业务接口执行角色权限校验和数据范围校验。",
        "做题提交接口在事务中完成答案判定、单题记录、场次进度更新和下一题选择。",
        "第 20 题提交后，后端在同一事务内完成场次结算、rating 更新和排行榜缓存失效。",
    ])
    h2(doc, "5.4 MySQL 5.5 兼容约束")
    add_bullets(doc, [
        "不使用 JSON 字段，复杂结构拆分为明细表或 varchar/text。",
        "不依赖窗口函数、CTE、生成列等高版本特性。",
        "时间字段使用 datetime，业务层统一处理时区。",
        "长文本字段使用 text，题目选项和答案拆表保存。",
        "索引字段长度需要控制，utf8mb4 下 varchar 索引应谨慎设计；若实际 MySQL 5.5 未启用 utf8mb4，可使用 utf8。",
    ])
    h2(doc, "5.5 Redis 使用边界")
    add_table(doc, ["用途", "Key 示例", "过期策略"], [
        ("登录态", "login:token:{tokenId}", "与 JWT 过期时间一致。"),
        ("token 黑名单", "auth:blacklist:{tokenId}", "到 token 自然过期为止。"),
        ("排行榜缓存", "rank:global:top100", "5 分钟或 rating 更新后删除。"),
        ("班级榜缓存", "rank:class:{classId}:top100", "5 分钟或本班学生 rating 更新后删除。"),
        ("幂等锁", "quiz:submit:lock:{sessionId}:{itemNo}", "10 秒，防止重复提交。"),
        ("配置缓存", "config:scoring", "30 分钟或管理员更新后删除。"),
    ], widths=[1800, 3900, 3660])
    add_page_break(doc)


def frontend_spec(doc):
    section_title(doc, "6. 前端页面与交互规格")
    add_para(doc, "前端采用 Vue3 + Vite + JavaScript 的极简组合，不强制 TypeScript、Pinia 或 UI 组件库。页面设计以清晰、稳定、可用为目标，本文档提供低保真页面规格，开发可根据团队 UI 习惯实现。")
    h2(doc, "6.1 路由清单")
    add_table(doc, ["路由", "页面", "角色", "说明"], [
        ("/login", "登录页", "未登录", "学生、教师、管理员统一登录。"),
        ("/register", "学生注册页", "未登录", "仅学生自助注册。"),
        ("/student/home", "学生首页", "学生", "账户设置、排行榜入口、开始做题按钮。"),
        ("/student/settings", "账户设置", "学生", "昵称、密码和基础资料。"),
        ("/leaderboard", "排行榜", "学生/教师/管理员", "全站榜或班级榜。"),
        ("/quiz/session/:id", "做题页", "学生", "展示当前题、选项/填空、计时和提交。"),
        ("/quiz/result/:id", "结果页", "学生", "总分、rating 变化、每题明细。"),
        ("/teacher/dashboard", "教师后台首页", "教师", "题库导入、学生管理入口。"),
        ("/teacher/questions/import", "题目导入", "教师/管理员", "Excel 上传与导入结果。"),
        ("/teacher/students", "学生设置", "教师/管理员", "班级学生列表与状态管理。"),
        ("/teacher/students/:id/rating", "rating 详情", "教师/管理员", "历史曲线数据和场次记录。"),
        ("/admin/teachers", "教师账号管理", "管理员", "创建、禁用、重置教师账号。"),
    ], widths=[2300, 2100, 1600, 3460], font_size=8.8)
    h2(doc, "6.2 学生首页")
    add_table(doc, ["区域", "元素", "行为"], [
        ("顶部", "用户昵称、当前 rating、退出按钮", "点击昵称进入账户设置，退出清除 token 并跳登录。"),
        ("主操作", "开始做题按钮", "点击调用 /quiz/start，成功后跳转做题页。"),
        ("入口", "排行榜按钮、账户设置按钮", "进入对应页面。"),
        ("状态", "最近一次成绩、rating 变化", "若无记录显示“暂无答题记录”。"),
        ("异常", "题库不足提示", "后端返回题库不足时弹窗提示联系教师。"),
    ], widths=[1500, 3100, 4760])
    h2(doc, "6.3 做题页")
    add_table(doc, ["组件", "交互", "注意事项"], [
        ("题干区域", "展示题型、章节、题干和当前题号。", "题目内容按后端快照展示，不允许前端自行拼装答案。"),
        ("选择题选项", "单选按钮或卡片式选项。", "提交前必须选择一个选项。"),
        ("填空输入", "文本输入框。", "前端只做非空校验，正确性由后端判定。"),
        ("计时器", "显示当前题用时和时间分提示。", "仅用于展示，计分以服务端时间为准。"),
        ("提交按钮", "提交后禁用，等待后端返回。", "防止重复点击，后端仍做幂等锁。"),
        ("反馈区", "显示是否正确、单题得分、下一题按钮。", "也可提交后自动进入下一题，保留短暂反馈。"),
    ], widths=[1800, 4300, 3260])
    h2(doc, "6.4 教师后台")
    add_table(doc, ["页面", "核心功能", "状态"], [
        ("后台首页", "展示题库总数、学生数、最近导入批次、快捷入口。", "无数据时显示引导文案。"),
        ("题目导入", "上传 Excel、展示校验结果、确认导入。", "失败行展示行号和错误原因。"),
        ("题目列表", "按章节、题型、难度、状态筛选。", "支持启用/禁用，不做复杂在线编辑。"),
        ("学生设置", "按班级查看学生，修改状态，重置密码。", "教师只能操作本班学生。"),
        ("rating 详情", "展示当前 rating、历史变化、最近场次和章节弱项。", "接口返回图表数据数组。"),
    ], widths=[1800, 5000, 2560])
    h2(doc, "6.5 前端 API 调用规范")
    add_bullets(doc, [
        "统一封装 request.js，自动添加 Authorization 请求头。",
        "HTTP 401 跳登录页，HTTP 403 显示无权限提示，业务 code 非 0 显示后端 message。",
        "做题提交接口必须处理重复点击、网络超时和页面刷新恢复。",
        "排行榜页面优先展示缓存结果，刷新按钮重新拉取最新数据。",
        "所有表单提交前做基础校验，但业务规则以后端为准。",
    ])
    add_page_break(doc)


def directory_structure(doc):
    section_title(doc, "7. 目录结构设计")
    h2(doc, "7.1 前端目录结构")
    front = [
        "frontend/",
        "  src/",
        "    api/                  # auth、quiz、leaderboard、teacher 等接口封装",
        "    assets/               # 静态图片、样式资源",
        "    components/           # 通用组件：按钮、表格、题目卡片、分页",
        "    router/               # Vue Router 路由和权限守卫",
        "    store/                # 简易状态模块或组合式状态封装",
        "    utils/                # request、token、format、validator",
        "    views/",
        "      auth/               # 登录、注册",
        "      student/            # 首页、设置、排行榜",
        "      quiz/               # 做题页、结果页",
        "      teacher/            # 教师后台",
        "      admin/              # 管理员页面",
        "    App.vue",
        "    main.js",
        "  vite.config.js",
        "  package.json",
    ]
    for line in front:
        add_para(doc, line, style="CodeLine")
    h2(doc, "7.2 后端目录结构")
    back = [
        "backend/",
        "  src/main/java/com/example/linear/",
        "    controller/           # REST Controller",
        "    service/              # 业务服务接口与实现",
        "    mapper/               # MyBatis Mapper 或 JDBC DAO",
        "    entity/               # 数据库实体",
        "    dto/                  # 请求与响应 DTO",
        "    config/               # Spring、Redis、Web、文件上传配置",
        "    security/             # JWT、过滤器、权限校验",
        "    common/               # ApiResponse、错误码、异常、分页",
        "    util/                 # 时间、密码、Excel、答案归一化工具",
        "  src/main/resources/",
        "    mapper/               # XML mapper",
        "    application.yml",
        "  pom.xml",
    ]
    for line in back:
        add_para(doc, line, style="CodeLine")
    h2(doc, "7.3 后端包职责边界")
    add_table(doc, ["包", "允许依赖", "禁止事项"], [
        ("controller", "service、dto、common", "禁止直接访问 mapper 或拼 SQL。"),
        ("service", "mapper、entity、dto、util", "禁止返回数据库实体给前端。"),
        ("mapper", "entity、基础参数", "禁止写业务判断和评分逻辑。"),
        ("security", "Redis、用户基础查询", "禁止包含具体业务流程。"),
        ("util", "纯工具方法", "禁止访问数据库和 Redis。"),
        ("common", "基础类", "禁止依赖业务模块。"),
    ], widths=[1700, 4200, 3460])
    add_page_break(doc)


def api_conventions(doc):
    section_title(doc, "8. API 总体约定")
    h2(doc, "8.1 URL 与方法")
    add_bullets(doc, [
        "统一前缀：/api/v1。",
        "查询使用 GET，新增使用 POST，更新使用 PUT，状态删除或禁用使用 DELETE 或 PUT /status。",
        "分页参数统一为 pageNo、pageSize，pageNo 从 1 开始。",
        "需要登录的接口必须携带 Authorization: Bearer {accessToken}。",
        "请求与响应均使用 application/json；Excel 上传使用 multipart/form-data。",
    ])
    h2(doc, "8.2 通用响应结构")
    for line in [
        "{",
        '  "code": 0,',
        '  "message": "success",',
        '  "data": {},',
        '  "traceId": "20260606-abcdef"',
        "}",
    ]:
        add_para(doc, line, style="CodeLine")
    h2(doc, "8.3 通用错误码")
    add_table(doc, ["code", "含义", "典型场景"], [
        ("0", "成功", "接口正常返回。"),
        ("40001", "参数错误", "缺少必填字段、格式错误、分页参数非法。"),
        ("40101", "未登录或 token 无效", "token 过期、Redis 会话不存在。"),
        ("40301", "无权限", "学生访问教师后台，教师访问非本班学生。"),
        ("40401", "资源不存在", "题目、场次、学生或班级不存在。"),
        ("40901", "重复操作", "重复提交答案、用户名重复、重复导入。"),
        ("42201", "业务规则不满足", "题库不足、场次已结束、题目状态不可用。"),
        ("50001", "系统内部错误", "未预期异常。"),
    ], widths=[1200, 3000, 5160])
    h2(doc, "8.4 分页响应结构")
    for line in [
        "{",
        '  "records": [],',
        '  "pageNo": 1,',
        '  "pageSize": 20,',
        '  "total": 100',
        "}",
    ]:
        add_para(doc, line, style="CodeLine")
    add_page_break(doc)


def api_docs(doc):
    section_title(doc, "9. API 接口文档")
    endpoints = [
        ("认证", "POST", "/api/v1/auth/register", "学生注册", "否", "username,password,nickname,classCode", "userId,role,initialRating"),
        ("认证", "POST", "/api/v1/auth/login", "统一登录", "否", "username,password", "accessToken,expiresIn,user,defaultRoute"),
        ("认证", "POST", "/api/v1/auth/logout", "退出登录", "是", "无", "success"),
        ("认证", "GET", "/api/v1/auth/profile", "当前用户资料", "是", "无", "userProfile"),
        ("认证", "PUT", "/api/v1/auth/password", "修改密码", "是", "oldPassword,newPassword", "success"),
        ("学生", "GET", "/api/v1/student/home", "学生首页数据", "学生", "无", "rating,recentSession,rankSummary"),
        ("学生", "PUT", "/api/v1/student/settings", "更新账户设置", "学生", "nickname,email", "profile"),
        ("排行", "GET", "/api/v1/leaderboard/global", "全站排行榜", "是", "pageNo,pageSize", "page records"),
        ("排行", "GET", "/api/v1/leaderboard/class/{classId}", "班级排行榜", "教师/管理员/本班学生", "pageNo,pageSize", "page records"),
        ("做题", "POST", "/api/v1/quiz/start", "开始 20 题场次", "学生", "无", "sessionId,question,itemNo"),
        ("做题", "GET", "/api/v1/quiz/sessions/{sessionId}/current", "恢复当前题", "学生", "sessionId", "currentQuestion,progress"),
        ("做题", "POST", "/api/v1/quiz/sessions/{sessionId}/answers", "提交答案", "学生", "itemNo,answer,clientSubmitAt", "score,nextQuestion/result"),
        ("做题", "GET", "/api/v1/quiz/sessions/{sessionId}/result", "获取场次结果", "学生", "sessionId", "summary,itemResults,ratingDelta"),
        ("做题", "GET", "/api/v1/quiz/sessions", "学生场次列表", "学生", "pageNo,pageSize", "page records"),
        ("题库", "POST", "/api/v1/teacher/questions/import", "Excel 导入题目", "教师/管理员", "file", "batchId,successCount,failedRows"),
        ("题库", "GET", "/api/v1/teacher/questions", "题目分页查询", "教师/管理员", "type,chapter,difficulty,status,page", "page records"),
        ("题库", "PUT", "/api/v1/teacher/questions/{id}/status", "启用/禁用题目", "教师/管理员", "status", "success"),
        ("题库", "GET", "/api/v1/teacher/question-imports/{batchId}", "导入批次详情", "教师/管理员", "batchId", "batch,failedRows"),
        ("教师", "GET", "/api/v1/teacher/classes", "教师班级列表", "教师/管理员", "无", "classes"),
        ("教师", "GET", "/api/v1/teacher/classes/{classId}/students", "班级学生列表", "教师/管理员", "keyword,status,page", "page records"),
        ("教师", "GET", "/api/v1/teacher/students/{studentId}/rating", "学生 rating 详情", "教师/管理员", "studentId", "profile,ratingHistory,sessions"),
        ("教师", "PUT", "/api/v1/teacher/students/{studentId}/status", "启用/禁用学生", "教师/管理员", "status,reason", "success"),
        ("教师", "POST", "/api/v1/teacher/students/{studentId}/reset-password", "重置学生密码", "教师/管理员", "newPassword", "success"),
        ("管理员", "POST", "/api/v1/admin/teachers", "创建教师账号", "管理员", "username,password,nickname", "teacherId"),
        ("管理员", "GET", "/api/v1/admin/teachers", "教师列表", "管理员", "keyword,status,page", "page records"),
        ("管理员", "PUT", "/api/v1/admin/teachers/{teacherId}/status", "启用/禁用教师", "管理员", "status,reason", "success"),
        ("管理员", "POST", "/api/v1/admin/classes", "创建班级", "管理员", "className,teacherId,classCode", "classId"),
        ("管理员", "PUT", "/api/v1/admin/classes/{classId}", "更新班级", "管理员", "className,teacherId,status", "success"),
        ("管理员", "GET", "/api/v1/admin/configs", "系统配置列表", "管理员", "无", "configs"),
        ("管理员", "PUT", "/api/v1/admin/configs/{key}", "更新系统配置", "管理员", "value", "success"),
    ]
    for group in ["认证", "学生", "排行", "做题", "题库", "教师", "管理员"]:
        h2(doc, f"9.{['认证','学生','排行','做题','题库','教师','管理员'].index(group)+1} {group}接口")
        rows = [(m, path, name, auth, req, resp) for g, m, path, name, auth, req, resp in endpoints if g == group]
        add_table(doc, ["方法", "路径", "名称", "权限", "请求关键字段", "响应关键字段"], rows, widths=[900, 2800, 1600, 1200, 2600, 1260], font_size=8.1)
        if group == "做题":
            h3(doc, "提交答案响应示例")
            for line in [
                "{",
                '  "itemNo": 8,',
                '  "isCorrect": true,',
                '  "rawScore": 92.5,',
                '  "timeScore": 17.5,',
                '  "usedSeconds": 114,',
                '  "nextQuestion": { "itemNo": 9, "questionId": 3051 }',
                "}",
            ]:
                add_para(doc, line, style="CodeLine")
        if group == "题库":
            h3(doc, "导入失败行示例")
            add_table(doc, ["行号", "字段", "错误原因"], [
                ("12", "difficulty_theta", "必须在 -3.0 到 3.0 之间。"),
                ("18", "answer", "填空题标准答案不能为空。"),
                ("21", "option_a", "选择题至少需要 4 个选项。"),
            ], widths=[1000, 2400, 5960], font_size=9.2)
    add_page_break(doc)


def database_design(doc):
    section_title(doc, "10. 数据库设计")
    add_para(doc, "数据库按 MySQL 5.5 设计，统一使用自增 bigint 主键、datetime 时间字段、tinyint 状态字段。为兼容 MySQL 5.5，不使用 JSON、窗口函数和生成列。以下字段长度可根据实际编码集微调，建议生产环境优先使用 utf8mb4；若 MySQL 5.5 实例不稳定支持 utf8mb4，则使用 utf8。")
    h2(doc, "10.1 表清单")
    tables = [
        ("users", "统一用户表", "登录凭据、角色、账号状态。"),
        ("student_profiles", "学生资料表", "学生班级、rating、统计字段。"),
        ("teacher_profiles", "教师资料表", "教师基础信息。"),
        ("classes", "班级表", "班级、邀请码、负责教师。"),
        ("questions", "题目主表", "题干、题型、章节、难度参数。"),
        ("question_options", "选择题选项表", "选项编码与内容。"),
        ("question_answer_keys", "标准答案表", "选择题答案、填空题答案与容差。"),
        ("question_import_batches", "题目导入批次表", "上传人、成功数、失败数。"),
        ("quiz_sessions", "答题场次表", "20 题场次状态、得分、rating 变化。"),
        ("quiz_session_items", "场次题目明细表", "每题快照、期望正确率、难度权重。"),
        ("answer_records", "答题记录表", "学生答案、用时、判题结果。"),
        ("rating_history", "rating 历史表", "每场 rating 前后变化。"),
        ("system_configs", "系统配置表", "K 值、选题窗口、容差默认值。"),
        ("audit_logs", "审计日志表", "后台关键操作记录。"),
    ]
    add_table(doc, ["表名", "中文名", "说明"], tables, widths=[2500, 2300, 4560], font_size=8.8)

    table_fields = {
        "users": [
            ("id", "bigint", "PK", "自增主键"),
            ("username", "varchar(64)", "UK", "登录用户名"),
            ("password_hash", "varchar(128)", "", "密码哈希"),
            ("role", "varchar(20)", "IDX", "STUDENT/TEACHER/ADMIN"),
            ("status", "tinyint", "IDX", "1 启用，0 禁用"),
            ("last_login_at", "datetime", "", "最后登录时间"),
            ("created_at", "datetime", "", "创建时间"),
            ("updated_at", "datetime", "", "更新时间"),
        ],
        "student_profiles": [
            ("id", "bigint", "PK", "自增主键"),
            ("user_id", "bigint", "UK", "关联 users.id"),
            ("class_id", "bigint", "IDX", "关联 classes.id"),
            ("nickname", "varchar(64)", "", "学生昵称"),
            ("real_name", "varchar(64)", "", "真实姓名，可为空"),
            ("rating", "decimal(10,2)", "IDX", "当前 rating"),
            ("completed_sessions", "int", "", "已完成场次数"),
            ("avg_raw_score", "decimal(6,2)", "", "平均单场展示分"),
            ("created_at", "datetime", "", "创建时间"),
            ("updated_at", "datetime", "", "更新时间"),
        ],
        "teacher_profiles": [
            ("id", "bigint", "PK", "自增主键"),
            ("user_id", "bigint", "UK", "关联 users.id"),
            ("nickname", "varchar(64)", "", "教师昵称"),
            ("real_name", "varchar(64)", "", "教师姓名"),
            ("email", "varchar(128)", "", "邮箱"),
            ("created_at", "datetime", "", "创建时间"),
            ("updated_at", "datetime", "", "更新时间"),
        ],
        "classes": [
            ("id", "bigint", "PK", "自增主键"),
            ("class_name", "varchar(100)", "IDX", "班级名称"),
            ("class_code", "varchar(32)", "UK", "学生注册邀请码"),
            ("teacher_id", "bigint", "IDX", "负责教师 user_id"),
            ("status", "tinyint", "IDX", "1 启用，0 禁用"),
            ("created_at", "datetime", "", "创建时间"),
            ("updated_at", "datetime", "", "更新时间"),
        ],
        "questions": [
            ("id", "bigint", "PK", "自增主键"),
            ("question_type", "varchar(20)", "IDX", "CHOICE/BLANK"),
            ("chapter_code", "varchar(20)", "IDX", "标准章节代码"),
            ("stem", "text", "", "题干"),
            ("difficulty_level", "tinyint", "IDX", "展示难度 1-5"),
            ("difficulty_theta", "decimal(6,3)", "IDX", "IRT 难度参数"),
            ("difficulty_weight", "decimal(6,3)", "", "内部做题分权重"),
            ("status", "tinyint", "IDX", "1 启用，0 禁用"),
            ("created_by", "bigint", "IDX", "创建教师或管理员 user_id"),
            ("import_batch_id", "bigint", "IDX", "导入批次"),
            ("created_at", "datetime", "", "创建时间"),
            ("updated_at", "datetime", "", "更新时间"),
        ],
        "question_options": [
            ("id", "bigint", "PK", "自增主键"),
            ("question_id", "bigint", "IDX", "关联 questions.id"),
            ("option_key", "varchar(10)", "", "A/B/C/D"),
            ("option_text", "text", "", "选项内容"),
            ("sort_order", "int", "", "排序"),
        ],
        "question_answer_keys": [
            ("id", "bigint", "PK", "自增主键"),
            ("question_id", "bigint", "IDX", "关联 questions.id"),
            ("answer_value", "varchar(500)", "", "标准答案文本"),
            ("answer_type", "varchar(20)", "", "EXACT/NUMBER/VECTOR/MATRIX"),
            ("tolerance", "decimal(10,4)", "", "数字容差，可为空"),
            ("is_primary", "tinyint", "", "是否主答案"),
        ],
        "question_import_batches": [
            ("id", "bigint", "PK", "自增主键"),
            ("file_name", "varchar(255)", "", "原文件名"),
            ("created_by", "bigint", "IDX", "上传人 user_id"),
            ("success_count", "int", "", "成功行数"),
            ("failed_count", "int", "", "失败行数"),
            ("failed_detail", "text", "", "失败行摘要，非 JSON 格式文本"),
            ("created_at", "datetime", "", "创建时间"),
        ],
        "quiz_sessions": [
            ("id", "bigint", "PK", "自增主键"),
            ("student_id", "bigint", "IDX", "学生 user_id"),
            ("status", "varchar(20)", "IDX", "IN_PROGRESS/COMPLETED/ABORTED"),
            ("total_items", "int", "", "固定 20"),
            ("answered_items", "int", "", "已答题数"),
            ("raw_total_score", "decimal(8,2)", "", "展示总分"),
            ("internal_score", "decimal(8,2)", "", "内部做题分"),
            ("rating_before", "decimal(10,2)", "", "开始前 rating"),
            ("rating_after", "decimal(10,2)", "", "结束后 rating"),
            ("rating_delta", "decimal(8,2)", "", "rating 变化"),
            ("started_at", "datetime", "", "开始时间"),
            ("finished_at", "datetime", "", "结束时间"),
        ],
        "quiz_session_items": [
            ("id", "bigint", "PK", "自增主键"),
            ("session_id", "bigint", "IDX", "场次 id"),
            ("item_no", "int", "IDX", "1-20"),
            ("question_id", "bigint", "IDX", "题目 id"),
            ("question_snapshot", "text", "", "题干与选项快照文本"),
            ("expected_probability", "decimal(6,4)", "", "选题时期望正确率"),
            ("difficulty_weight", "decimal(6,3)", "", "选题时难度权重"),
            ("served_at", "datetime", "", "发题时间"),
        ],
        "answer_records": [
            ("id", "bigint", "PK", "自增主键"),
            ("session_id", "bigint", "IDX", "场次 id"),
            ("session_item_id", "bigint", "UK", "一题只接受一条有效答案"),
            ("student_id", "bigint", "IDX", "学生 user_id"),
            ("answer_text", "varchar(1000)", "", "学生提交答案"),
            ("normalized_answer", "varchar(1000)", "", "归一化后答案"),
            ("is_correct", "tinyint", "IDX", "1 正确，0 错误"),
            ("used_seconds", "int", "", "用时秒数"),
            ("time_score", "decimal(6,2)", "", "时间分"),
            ("raw_score", "decimal(6,2)", "", "单题展示分"),
            ("created_at", "datetime", "", "提交时间"),
        ],
        "rating_history": [
            ("id", "bigint", "PK", "自增主键"),
            ("student_id", "bigint", "IDX", "学生 user_id"),
            ("session_id", "bigint", "UK", "场次 id"),
            ("rating_before", "decimal(10,2)", "", "更新前"),
            ("rating_after", "decimal(10,2)", "", "更新后"),
            ("rating_delta", "decimal(8,2)", "", "变化值"),
            ("reason", "varchar(50)", "", "QUIZ_COMPLETED/MANUAL_ADJUST"),
            ("created_at", "datetime", "IDX", "创建时间"),
        ],
        "system_configs": [
            ("id", "bigint", "PK", "自增主键"),
            ("config_key", "varchar(100)", "UK", "配置键"),
            ("config_value", "varchar(500)", "", "配置值"),
            ("description", "varchar(500)", "", "说明"),
            ("updated_by", "bigint", "", "更新人"),
            ("updated_at", "datetime", "", "更新时间"),
        ],
        "audit_logs": [
            ("id", "bigint", "PK", "自增主键"),
            ("operator_id", "bigint", "IDX", "操作人 user_id"),
            ("operator_role", "varchar(20)", "", "操作人角色"),
            ("action", "varchar(100)", "IDX", "操作类型"),
            ("target_type", "varchar(50)", "", "对象类型"),
            ("target_id", "bigint", "", "对象 id"),
            ("detail", "text", "", "详情文本"),
            ("ip", "varchar(64)", "", "IP"),
            ("created_at", "datetime", "IDX", "创建时间"),
        ],
    }
    for idx, (name, fields) in enumerate(table_fields.items(), start=1):
        h2(doc, f"10.{idx + 1} {name}")
        add_table(doc, ["字段", "类型", "索引", "说明"], fields, widths=[2300, 2100, 1400, 3560], font_size=8.2)

    h2(doc, "10.16 关键索引建议")
    add_table(doc, ["表", "索引", "原因"], [
        ("users", "uk_username(username)", "登录查询和唯一性校验。"),
        ("student_profiles", "idx_class_rating(class_id, rating)", "班级排行榜。"),
        ("questions", "idx_pool(status, question_type, chapter_code, difficulty_theta)", "自适应选题候选过滤。"),
        ("quiz_sessions", "idx_student_time(student_id, started_at)", "学生历史场次。"),
        ("answer_records", "uk_session_item(session_item_id)", "防止重复提交。"),
        ("rating_history", "idx_student_created(student_id, created_at)", "rating 曲线。"),
    ], widths=[2100, 3700, 3560])
    add_page_break(doc)


def excel_import(doc):
    section_title(doc, "11. 题库 Excel 导入规范")
    h2(doc, "11.1 表头定义")
    add_table(doc, ["列名", "必填", "示例", "说明"], [
        ("question_type", "是", "CHOICE", "CHOICE 或 BLANK。"),
        ("chapter_code", "是", "MAT", "标准章节代码。"),
        ("stem", "是", "矩阵 A 可逆的充分必要条件是？", "题干文本。"),
        ("option_a", "选择题必填", "det(A) != 0", "选项 A。"),
        ("option_b", "选择题必填", "rank(A) = 0", "选项 B。"),
        ("option_c", "选择题必填", "A = 0", "选项 C。"),
        ("option_d", "选择题必填", "A 不存在", "选项 D。"),
        ("answer", "是", "A", "选择题填选项，填空题填标准答案。"),
        ("answer_alt", "否", "1;1.0", "多个可接受答案用分号分隔。"),
        ("answer_type", "填空题建议", "NUMBER", "EXACT/NUMBER/VECTOR/MATRIX。"),
        ("tolerance", "否", "0.001", "数字答案容差。"),
        ("difficulty_level", "是", "3", "1 到 5。"),
        ("difficulty_theta", "是", "0.5", "-3.0 到 3.0。"),
        ("difficulty_weight", "否", "1.1", "默认由 difficulty_level 推导。"),
    ], widths=[1900, 1400, 2700, 3360], font_size=8.1)
    h2(doc, "11.2 标准章节代码")
    add_table(doc, ["代码", "章节", "示例主题"], [
        ("DET", "行列式", "行列式性质、展开、克拉默法则。"),
        ("MAT", "矩阵", "矩阵运算、逆矩阵、初等变换、秩。"),
        ("LES", "线性方程组", "解的结构、齐次/非齐次方程组。"),
        ("VEC", "向量空间", "线性相关、基、维数、坐标。"),
        ("EIG", "特征值与特征向量", "特征多项式、相似对角化。"),
        ("QUAD", "二次型", "合同变换、正定性、标准形。"),
    ], widths=[1200, 2400, 5760])
    h2(doc, "11.3 导入校验规则")
    add_bullets(doc, [
        "Excel 第一行必须为表头，系统按列名读取，不按固定列序读取。",
        "选择题必须至少包含 A/B/C/D 四个选项，答案必须属于已有选项。",
        "填空题 answer 不能为空，answer_alt 可配置多个可接受答案。",
        "difficulty_theta 必须在 -3.0 到 3.0，difficulty_level 必须在 1 到 5。",
        "同一批次中题干、题型、章节、答案完全相同的题视为重复，提示教师确认。",
        "失败行不写入题库；成功行正常写入；批次表记录成功数和失败数。",
    ])
    h2(doc, "11.4 填空题答案归一化")
    add_table(doc, ["处理", "规则"], [
        ("空白字符", "去除首尾空格，连续空格归一为空格。"),
        ("全半角", "全角数字、英文字母和常见符号转半角。"),
        ("大小写", "英文答案默认忽略大小写。"),
        ("数字", "可解析为数字时按 tolerance 比较。"),
        ("向量", "要求格式如 [1,0,-1]，归一化括号和分隔符后比对。"),
        ("矩阵", "要求格式如 [[1,0],[0,1]]，归一化后比对。"),
    ], widths=[1800, 7560])
    add_page_break(doc)


def security_and_ops(doc):
    section_title(doc, "12. 安全、异常与运维配置")
    h2(doc, "12.1 JWT + Redis 认证")
    add_table(doc, ["项目", "要求"], [
        ("accessToken", "包含 userId、role、tokenId、过期时间，不包含密码和敏感信息。"),
        ("Redis 会话", "login:token:{tokenId} 保存 userId、role、状态和过期时间。"),
        ("退出登录", "删除会话键并写入 blacklist，防止 token 在自然过期前继续使用。"),
        ("密码策略", "至少 8 位，包含字母和数字；后台创建初始密码后要求首次修改。"),
        ("接口权限", "所有后台接口必须校验角色，教师还要校验班级数据范围。"),
    ], widths=[2200, 7160])
    h2(doc, "12.2 异常处理")
    add_bullets(doc, [
        "业务异常使用 BusinessException，包含 code 和 message。",
        "参数校验异常统一返回 40001，并列出字段错误。",
        "权限异常统一返回 40301，禁止暴露内部数据范围判断细节。",
        "系统异常统一返回 50001，并在日志中记录 traceId。",
        "文件导入异常不应中断整个服务，导入失败细节返回给教师。",
    ])
    h2(doc, "12.3 配置项")
    add_table(doc, ["配置键", "默认值", "说明"], [
        ("quiz.totalItems", "20", "每场题目数量。"),
        ("score.fullTimeSeconds", "60", "时间满分阈值。"),
        ("score.zeroTimeSeconds", "240", "时间分衰减至 0 的阈值。"),
        ("rating.initial", "1000", "学生初始 rating。"),
        ("rating.k.new", "40", "前 10 场 K 值。"),
        ("rating.k.middle", "28", "10 到 49 场 K 值。"),
        ("rating.k.stable", "18", "50 场以后 K 值。"),
        ("rating.delta.max", "35", "单场最大 rating 变化。"),
        ("selection.p.min", "0.45", "优先候选最低期望正确率。"),
        ("selection.p.max", "0.75", "优先候选最高期望正确率。"),
        ("answer.defaultTolerance", "0.001", "数字填空题默认容差。"),
    ], widths=[2800, 1600, 4960], font_size=8.5)
    h2(doc, "12.4 日志与审计")
    add_table(doc, ["日志类型", "内容", "保留建议"], [
        ("访问日志", "接口路径、用户、状态码、耗时、traceId。", "30 天。"),
        ("业务日志", "场次创建、提交答案、rating 更新、导入结果。", "180 天。"),
        ("审计日志", "教师账号、班级、学生状态、系统配置变更。", "至少 1 年。"),
        ("错误日志", "异常堆栈、traceId、请求摘要。", "按磁盘容量滚动。"),
    ], widths=[1800, 5200, 2360])
    add_page_break(doc)


def coding_standards(doc):
    section_title(doc, "13. 编码规范")
    h2(doc, "13.1 前端规范")
    add_bullets(doc, [
        "文件名使用 kebab-case，组件名使用 PascalCase。",
        "API 封装按业务模块拆分，禁止在页面中硬编码完整 URL。",
        "表单校验先做必填和格式校验，复杂业务校验以后端为准。",
        "token 统一由 utils/token.js 读写，禁止散落到页面组件。",
        "路由守卫负责登录态和角色跳转，页面内部只处理业务展示。",
        "做题页提交后立即禁用按钮，等待响应后再允许下一步操作。",
    ])
    h2(doc, "13.2 后端规范")
    add_bullets(doc, [
        "Controller 只做参数接收和响应包装，业务逻辑放在 Service。",
        "Service 方法名使用动词开头，如 startQuizSession、submitAnswer、updateRating。",
        "DTO 与 Entity 分离，禁止直接把 Entity 暴露给前端。",
        "所有写操作在 Service 层声明事务，尤其是答题提交和 rating 更新。",
        "Mapper 只负责数据访问，不包含评分、权限和选题逻辑。",
        "常量集中管理，如角色、状态、题型、章节代码和错误码。",
    ])
    h2(doc, "13.3 SQL 规范")
    add_bullets(doc, [
        "所有表必须包含主键，核心业务表包含 created_at 和 updated_at。",
        "查询列表必须带分页，后台导出类需求另行设计。",
        "高频查询建立组合索引，索引顺序按过滤字段和排序字段设计。",
        "禁止在 SQL 中拼接未校验字符串，动态查询使用参数绑定。",
        "MySQL 5.5 下避免依赖高版本函数，复杂统计由业务层或分步 SQL 完成。",
    ])
    h2(doc, "13.4 接口命名规范")
    add_table(doc, ["类型", "规范", "示例"], [
        ("集合查询", "GET /resources", "GET /api/v1/teacher/questions"),
        ("详情查询", "GET /resources/{id}", "GET /api/v1/quiz/sessions/{sessionId}/result"),
        ("创建", "POST /resources", "POST /api/v1/admin/teachers"),
        ("更新", "PUT /resources/{id}", "PUT /api/v1/admin/classes/{classId}"),
        ("动作", "POST /resources/{id}/action", "POST /api/v1/teacher/students/{id}/reset-password"),
    ], widths=[1800, 3900, 3660])


def tests(doc):
    section_title(doc, "14. 测试与验收")
    h2(doc, "14.1 功能测试场景")
    cases = [
        ("AUTH-001", "学生注册", "输入合法用户名、密码、昵称、班级邀请码。", "注册成功，rating 初始化为 1000。"),
        ("AUTH-002", "重复用户名", "使用已存在用户名注册。", "返回 40901，数据库不新增用户。"),
        ("AUTH-003", "教师登录", "使用管理员创建的教师账号登录。", "跳转教师后台首页。"),
        ("QUIZ-001", "开始做题", "学生点击开始做题。", "创建场次并返回第 1 题。"),
        ("QUIZ-002", "选择题答对", "60 秒内提交正确选项。", "rawScore=100，记录 isCorrect=1。"),
        ("QUIZ-003", "选择题答错", "提交错误选项。", "rawScore=0，下一题难度可能下降。"),
        ("QUIZ-004", "时间分衰减", "第 120 秒答对。", "timeScore=25*(240-120)/180=16.67。"),
        ("QUIZ-005", "超过 240 秒答对", "第 300 秒答对。", "rawScore=75。"),
        ("QUIZ-006", "填空容差", "标准答案 1，容差 0.001，提交 1.0005。", "判定正确。"),
        ("QUIZ-007", "重复提交", "同一题连续提交两次。", "第二次返回 40901。"),
        ("QUIZ-008", "完整 20 题", "连续完成 20 题。", "场次状态 COMPLETED，生成 rating_history。"),
        ("ADAPT-001", "连续高表现", "连续答对且用时短。", "下一题 difficulty_theta 平均上升。"),
        ("ADAPT-002", "连续低表现", "连续答错。", "下一题 difficulty_theta 平均下降。"),
        ("RANK-001", "排行榜刷新", "学生完成场次 rating 变化。", "全站榜和班级榜缓存失效并可查到新排名。"),
        ("IMPORT-001", "Excel 成功导入", "上传合法题库。", "成功写入题目、选项和答案。"),
        ("IMPORT-002", "Excel 失败行", "部分行缺少答案。", "返回失败行号，成功行正常导入。"),
        ("TEACH-001", "班级学生列表", "教师查询本班学生。", "只返回教师负责班级学生。"),
        ("TEACH-002", "越权详情", "教师访问其他班学生 rating。", "返回 40301。"),
        ("ADMIN-001", "创建教师", "管理员创建教师账号。", "账号可登录，审计日志写入。"),
        ("CONFIG-001", "更新 K 值", "管理员更新 rating.k.new。", "配置缓存失效，后续场次使用新值。"),
    ]
    add_table(doc, ["编号", "场景", "输入/操作", "预期结果"], cases, widths=[1200, 2000, 3600, 2560], font_size=8.0)
    h2(doc, "14.2 接口测试")
    add_bullets(doc, [
        "每个接口至少覆盖成功、参数错误、未登录、无权限四类用例。",
        "做题提交接口需要覆盖重复提交、场次结束后提交、题号不匹配、题库不足。",
        "Excel 导入接口需要覆盖文件类型错误、空文件、表头错误、部分失败和全部成功。",
        "排行榜接口需要覆盖缓存命中、缓存失效、同 rating 排序稳定性。",
    ])
    h2(doc, "14.3 性能验收")
    add_table(doc, ["指标", "目标"], [
        ("登录接口", "P95 响应时间 <= 300ms。"),
        ("开始做题", "P95 响应时间 <= 500ms。"),
        ("提交答案", "P95 响应时间 <= 700ms，包含判题与下一题选择。"),
        ("排行榜查询", "缓存命中 P95 <= 200ms。"),
        ("Excel 导入", "1000 行题库 30 秒内完成解析和入库。"),
    ], widths=[2400, 6960])
    h2(doc, "14.4 文档交付验收")
    add_bullets(doc, [
        "业务流程、技术架构、目录结构、API 文档、数据库设计、接口、编码规范全部包含。",
        "评分公式明确，单题分、内部做题分、rating 更新、选题规则可以直接实现。",
        "数据库表结构兼容 MySQL 5.5，不使用 JSON 字段。",
        "最终 Word 文档可正常打开，表格不应出现明显截断、重叠或乱码。",
    ])
    add_page_break(doc)


def appendix(doc):
    section_title(doc, "15. 附录")
    h2(doc, "15.1 章节权重建议")
    add_table(doc, ["章节", "初始占比", "说明"], [
        ("行列式 DET", "15%", "基础计算与性质，适合低到中难度。"),
        ("矩阵 MAT", "25%", "线代核心，覆盖面最广。"),
        ("线性方程组 LES", "20%", "与矩阵和向量空间关联强。"),
        ("向量空间 VEC", "15%", "概念题和判断题较多。"),
        ("特征值与特征向量 EIG", "15%", "中高难度题核心来源。"),
        ("二次型 QUAD", "10%", "偏后续章节，题量可略少。"),
    ], widths=[2500, 1700, 5160])
    h2(doc, "15.2 推荐开发里程碑")
    add_table(doc, ["阶段", "内容", "交付物"], [
        ("M1 基础框架", "前后端工程、数据库初始化、登录注册。", "可登录的学生/教师/管理员。"),
        ("M2 题库导入", "Excel 解析、题库入库、题目列表。", "教师可导入并查看题目。"),
        ("M3 做题流程", "20 题场次、提交答案、单题计分。", "学生可完成一场刷题。"),
        ("M4 自适应与 rating", "IRT 选题、内部做题分、Elo 更新。", "排行榜按 rating 更新。"),
        ("M5 后台详情", "学生设置、rating 详情、班级榜。", "教师可管理班级学生。"),
        ("M6 测试上线", "接口测试、边界测试、性能检查。", "验收报告和上线配置。"),
    ], widths=[1800, 5200, 2360])
    h2(doc, "15.3 典型 SQL DDL 片段")
    for line in [
        "CREATE TABLE users (",
        "  id BIGINT NOT NULL AUTO_INCREMENT,",
        "  username VARCHAR(64) NOT NULL,",
        "  password_hash VARCHAR(128) NOT NULL,",
        "  role VARCHAR(20) NOT NULL,",
        "  status TINYINT NOT NULL DEFAULT 1,",
        "  created_at DATETIME NOT NULL,",
        "  updated_at DATETIME NOT NULL,",
        "  PRIMARY KEY (id),",
        "  UNIQUE KEY uk_username (username)",
        ") ENGINE=InnoDB DEFAULT CHARSET=utf8;",
        "",
        "CREATE TABLE quiz_sessions (",
        "  id BIGINT NOT NULL AUTO_INCREMENT,",
        "  student_id BIGINT NOT NULL,",
        "  status VARCHAR(20) NOT NULL,",
        "  total_items INT NOT NULL DEFAULT 20,",
        "  answered_items INT NOT NULL DEFAULT 0,",
        "  raw_total_score DECIMAL(8,2) DEFAULT 0,",
        "  internal_score DECIMAL(8,2) DEFAULT 0,",
        "  rating_before DECIMAL(10,2) NOT NULL,",
        "  rating_after DECIMAL(10,2) DEFAULT NULL,",
        "  rating_delta DECIMAL(8,2) DEFAULT NULL,",
        "  started_at DATETIME NOT NULL,",
        "  finished_at DATETIME DEFAULT NULL,",
        "  PRIMARY KEY (id),",
        "  KEY idx_student_time (student_id, started_at)",
        ") ENGINE=InnoDB DEFAULT CHARSET=utf8;",
    ]:
        add_para(doc, line, style="CodeLine")
    h2(doc, "15.4 实现风险与处理")
    add_table(doc, ["风险", "影响", "处理"], [
        ("题库难度标定不准", "自适应选题初期可能偏难或偏易。", "允许教师调整 difficulty_theta，系统记录答题统计辅助校准。"),
        ("题库数量不足", "动态选题候选不足，题目重复风险上升。", "放宽候选区间，后台显示章节和难度缺口。"),
        ("填空误判", "学生体验受影响。", "使用多答案、归一化和容差；复杂等价后续扩展。"),
        ("刷榜", "排行榜公平性下降。", "K 值衰减、单场 rating delta 上限、审计异常场次。"),
        ("MySQL 5.5 限制", "复杂统计 SQL 难写。", "把复杂统计拆分到业务层或定时任务。"),
    ], widths=[2200, 3300, 3860])


def set_headers_footers(doc):
    for section in doc.sections:
        section.different_first_page_header_footer = True
        header = section.header
        p = header.paragraphs[0]
        p.alignment = WD_ALIGN_PARAGRAPH.RIGHT
        if not p.runs:
            add_run_text(p, "线性代数自适应刷题网站项目设计文档", color=MUTED, size=9)
        footer = section.footer
        fp = footer.paragraphs[0]
        fp.alignment = WD_ALIGN_PARAGRAPH.CENTER
        if not fp.runs:
            add_run_text(fp, "第 ", color=MUTED, size=9)
            add_field(fp, "PAGE")
            add_run_text(fp, " 页", color=MUTED, size=9)


def add_update_fields_setting(docx_path):
    replacements = {}
    with zipfile.ZipFile(docx_path, "r") as zf:
        settings_name = "word/settings.xml"
        root = ET.fromstring(zf.read(settings_name))
        ns = {"w": "http://schemas.openxmlformats.org/wordprocessingml/2006/main"}
        if root.find("w:updateFields", ns) is None:
            elem = ET.Element("{http://schemas.openxmlformats.org/wordprocessingml/2006/main}updateFields")
            elem.set("{http://schemas.openxmlformats.org/wordprocessingml/2006/main}val", "true")
            root.append(elem)
        replacements[settings_name] = ET.tostring(root, encoding="utf-8", xml_declaration=True)

        temp_path = docx_path.with_suffix(".tmp.docx")
        with zipfile.ZipFile(temp_path, "w", zipfile.ZIP_DEFLATED) as out:
            for item in zf.infolist():
                if item.filename in replacements:
                    out.writestr(item, replacements[item.filename])
                else:
                    out.writestr(item, zf.read(item.filename))
    temp_path.replace(docx_path)


def build():
    doc = setup_document()
    cover(doc)
    doc_control(doc)
    overview(doc)
    roles_permissions(doc)
    business_flows(doc)
    scoring(doc)
    architecture(doc)
    frontend_spec(doc)
    directory_structure(doc)
    api_conventions(doc)
    api_docs(doc)
    database_design(doc)
    excel_import(doc)
    security_and_ops(doc)
    coding_standards(doc)
    tests(doc)
    appendix(doc)
    set_headers_footers(doc)
    doc.save(OUT)
    return OUT


if __name__ == "__main__":
    path = build()
    print(path.resolve())
