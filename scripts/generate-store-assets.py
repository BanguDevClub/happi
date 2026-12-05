#!/usr/bin/env python3
"""Generate Happi's Play Store icon, feature graphic and localized screenshots.

The visuals are deterministic HTML/CSS compositions built from the app's
Compose design tokens, copy, and seeded demo data. They are rendered locally
with headless Chrome; no network access is used. Bundled app fonts are embedded
as data URLs so the result does not depend on system fonts.

Requirements:
  - Python 3.10+
  - Pillow
  - Google Chrome or Chromium in PATH (or --chrome / CHROME_PATH)

Outputs (default):
  store-assets/icon/happi-icon.svg
  store-assets/icon/happi-icon-512.png
  store-assets/feature-graphic/{en-US,pt-BR}-1024x500.png
  store-assets/phone/{en-US,pt-BR}/01-upcoming.png ... 04-backup.png
  store-assets/tablet/{en-US,pt-BR}/01-upcoming.png ... 04-backup.png
  store-assets/manifest.json
"""

from __future__ import annotations

import argparse
import base64
import calendar
import hashlib
import html
import json
import os
import shutil
import subprocess
import sys
import tempfile
from dataclasses import dataclass
from datetime import date
from functools import lru_cache
from pathlib import Path

try:
    from PIL import Image
except ImportError:  # pragma: no cover - only reached on unsupported machines
    print("error: Pillow is required (pip install Pillow).", file=sys.stderr)
    raise SystemExit(2)

ROOT = Path(__file__).resolve().parent.parent
FONT_DIR = ROOT / "app/src/main/res/font"
DEFAULT_OUTPUT = ROOT / "store-assets"

PHONE_WIDTH = 1080
PHONE_HEIGHT = 1920
TABLET_WIDTH = 1600
TABLET_HEIGHT = 2560
FEATURE_WIDTH = 1024
FEATURE_HEIGHT = 500
TODAY = date(2026, 12, 2)
SELECTED_DAY = 7
CALENDAR_YEAR = 2026
CALENDAR_MONTH = 12
SCREEN_ORDER = ("upcoming", "calendar", "add", "backup")
SCREEN_FILE_NAMES = {
    "upcoming": "01-upcoming",
    "calendar": "02-calendar",
    "add": "03-add-birthday",
    "backup": "04-backup",
}


@dataclass(frozen=True)
class Device:
    key: str
    width: int
    height: int
    app_width: int
    app_height: int
    frame_width: int
    frame_height: int
    frame_left: int
    frame_top: int
    frame_radius: int
    scale: float
    brand_left: int
    brand_top: int
    brand_mark: int
    brand_name: int
    brand_kicker: int
    headline_top: int
    headline_size: int
    sub_top: int
    sub_size: int
    footer_bottom: int
    footer_size: int


DEVICES = {
    "phone": Device(
        key="phone",
        width=PHONE_WIDTH,
        height=PHONE_HEIGHT,
        app_width=360,
        app_height=720,
        frame_width=800,
        frame_height=1600,
        frame_left=140,
        frame_top=244,
        frame_radius=46,
        scale=800 / 360,
        brand_left=64,
        brand_top=50,
        brand_mark=58,
        brand_name=36,
        brand_kicker=11,
        headline_top=124,
        headline_size=56,
        sub_top=193,
        sub_size=25,
        footer_bottom=18,
        footer_size=20,
    ),
    "tablet": Device(
        key="tablet",
        width=TABLET_WIDTH,
        height=TABLET_HEIGHT,
        app_width=600,
        app_height=960,
        frame_width=1280,
        frame_height=2048,
        frame_left=160,
        frame_top=380,
        frame_radius=34,
        scale=1280 / 600,
        brand_left=100,
        brand_top=76,
        brand_mark=72,
        brand_name=46,
        brand_kicker=13,
        headline_top=176,
        headline_size=88,
        sub_top=292,
        sub_size=36,
        footer_bottom=54,
        footer_size=28,
    ),
}


TAGS = {
    "family": {"en-US": "Family", "pt-BR": "Família", "color": "#006483"},
    "friends": {"en-US": "Friends", "pt-BR": "Amigos", "color": "#AD3130"},
    "work": {"en-US": "Work", "pt-BR": "Trabalho", "color": "#1E8E3E"},
    "vip": {"en-US": "VIP", "pt-BR": "VIP", "color": "#B06000"},
}


@dataclass(frozen=True)
class Birthday:
    name: str
    born: date
    tags: tuple[str, ...]
    days: int


BIRTHDAYS = (
    Birthday("Rafael Costa", date(1992, 12, 4), ("friends",), 2),
    Birthday("Marina Silva", date(1995, 12, 7), ("family", "vip"), 5),
    Birthday("Lucas Ferreira", date(1990, 12, 15), ("work",), 13),
    Birthday("Beatriz Almeida", date(1998, 12, 22), ("family",), 20),
    Birthday("Gabriel Santos", date(1994, 1, 5), ("friends", "vip"), 34),
    Birthday("Sofia Oliveira", date(1997, 1, 18), ("work",), 47),
)


UI = {
    "en-US": {
        "language": "EN",
        "brand_kicker": "BIRTHDAY MANAGER",
        "footer": "100% local  •  No ads",
        "captions": {
            "upcoming": ("Never miss a birthday.", "Countdowns, tags and the people who matter."),
            "calendar": ("Your whole year, at a glance.", "Every celebration on one clear calendar."),
            "add": ("Add a birthday in seconds.", "Name, date and tags with a live card preview."),
            "backup": ("Your memories. Your device.", "Portable text backups. No cloud, no account."),
        },
        "subtitle_upcoming": "Birthdays",
        "subtitle_calendar": "Calendar",
        "nav_upcoming": "Upcoming",
        "nav_calendar": "Calendar",
        "title_upcoming": "Upcoming birthdays",
        "title_next_birthday": "Next birthday",
        "search": "Search people…",
        "filter_all": "All",
        "group": "Group",
        "days_short": "{n}d",
        "days_unit": "days",
        "title_new_birthday": "New birthday",
        "saved_locally": "Saved locally on your device",
        "preview_card": "Card preview",
        "name": "Name",
        "name_placeholder": "e.g. Marina Silva",
        "date": "Birth date",
        "date_value": "Dec 12, 1998",
        "tags": "Tags",
        "selected_tags": "2 selected",
        "new_tag_placeholder": "Create new tag…",
        "add_tag": "Add tag",
        "cancel": "Cancel",
        "save": "Save birthday",
        "calendar_in": "Birthdays in December 2026",
        "calendar_day": "Day 7 · Dec",
        "backup_title": "Backup and restore",
        "backup_subtitle": "Text files on this device",
        "backup_intro": "Happi never sends your data anywhere. Export a text file to keep a copy, or import one to recover your birthdays.",
        "export_title": "Export birthdays",
        "export_body": "Create a text file with every birthday and its tags.",
        "export": "Export .txt",
        "import_title": "Import birthdays",
        "import_body": "Add birthdays from a Happi text file. Duplicates are ignored.",
        "import": "Import .txt",
        "format_title": "File format",
        "format_body": "One birthday per line: name | YYYY-MM-DD | tag | tag.",
        "format_sample": "Marina Silva | 1995-12-07 | Family | VIP\nRafael Costa | 1992-12-04",
        "privacy_title": "Privacy policy",
        "privacy_subtitle": "How Happi handles your data",
        "month_year": "December 2026",
        "month_short": "Dec",
        "weekdays": ("S", "M", "T", "W", "T", "F", "S"),
    },
    "pt-BR": {
        "language": "PT",
        "brand_kicker": "GERENCIADOR DE ANIVERSÁRIOS",
        "footer": "100% local  •  Sem anúncios",
        "captions": {
            "upcoming": ("Nunca perca um aniversário.", "Contagens, tags e quem importa."),
            "calendar": ("Seu ano inteiro, de relance.", "Cada comemoração em um calendário claro."),
            "add": ("Cadastre em segundos.", "Nome, data e tags com prévia do cartão."),
            "backup": ("Suas memórias. Seu aparelho.", "Backup em texto. Sem nuvem, sem conta."),
        },
        "subtitle_upcoming": "Aniversários",
        "subtitle_calendar": "Calendário",
        "nav_upcoming": "Próximos",
        "nav_calendar": "Calendário",
        "title_upcoming": "Próximos aniversários",
        "title_next_birthday": "Próximo aniversário",
        "search": "Buscar pessoa…",
        "filter_all": "Todos",
        "group": "Agrupar",
        "days_short": "{n}d",
        "days_unit": "dias",
        "title_new_birthday": "Novo aniversário",
        "saved_locally": "Salvo localmente no seu aparelho",
        "preview_card": "Prévia do cartão",
        "name": "Nome",
        "name_placeholder": "Ex.: Marina Silva",
        "date": "Data de nascimento",
        "date_value": "12/12/1998",
        "tags": "Tags",
        "selected_tags": "2 selecionadas",
        "new_tag_placeholder": "Criar nova tag…",
        "add_tag": "Criar tag",
        "cancel": "Cancelar",
        "save": "Salvar aniversário",
        "calendar_in": "Aniversários em Dezembro 2026",
        "calendar_day": "Dia 7 · Dez",
        "backup_title": "Backup e restauração",
        "backup_subtitle": "Arquivos de texto neste aparelho",
        "backup_intro": "O Happi não envia seus dados para lugar nenhum. Exporte um arquivo de texto para guardar uma cópia, ou importe um para recuperar seus aniversários.",
        "export_title": "Exportar aniversários",
        "export_body": "Crie um arquivo de texto com todos os aniversários e suas tags.",
        "export": "Exportar .txt",
        "import_title": "Importar aniversários",
        "import_body": "Adicione aniversários de um arquivo de texto do Happi. Duplicados são ignorados.",
        "import": "Importar .txt",
        "format_title": "Formato do arquivo",
        "format_body": "Um aniversário por linha: nome | AAAA-MM-DD | tag | tag.",
        "format_sample": "Marina Silva | 1995-12-07 | Família | VIP\nRafael Costa | 1992-12-04",
        "privacy_title": "Política de privacidade",
        "privacy_subtitle": "Como o Happi trata seus dados",
        "month_year": "Dezembro 2026",
        "month_short": "Dez",
        "weekdays": ("D", "S", "T", "Q", "Q", "S", "S"),
    },
}


ICONS = {
    "search": '<circle cx="11" cy="11" r="7"/><path d="m16 16 4 4"/>',
    "group": (
        '<rect x="3" y="3" width="7" height="7" rx="2"/>'
        '<rect x="14" y="3" width="7" height="7" rx="2"/>'
        '<rect x="3" y="14" width="7" height="7" rx="2"/>'
        '<rect x="14" y="14" width="7" height="7" rx="2"/>'
    ),
    "tag": '<path d="M20.6 13.4 13.4 20.6a2 2 0 0 1-2.8 0L2 12V2h10l8.6 8.6a2 2 0 0 1 0 2.8Z"/><circle cx="7" cy="7" r="1.4"/>',
    "transfer": (
        '<path d="m17 3 4 4-4 4"/><path d="M3 7h18"/>'
        '<path d="m7 21-4-4 4-4"/><path d="M21 17H3"/>'
    ),
    "globe": '<circle cx="12" cy="12" r="9"/><path d="M3 12h18"/><path d="M12 3a15 15 0 0 1 0 18a15 15 0 0 1 0-18"/>',
    "calendar": '<rect x="3" y="4" width="18" height="17" rx="2"/><path d="M16 2v4M8 2v4M3 10h18"/>',
    "plus": '<path d="M12 5v14M5 12h14"/>',
    "back": '<path d="m15 18-6-6 6-6"/>',
    "lock": '<rect x="4" y="10" width="16" height="11" rx="2"/><path d="M8 10V7a4 4 0 0 1 8 0v3"/>',
    "download": '<path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><path d="m7 10 5 5 5-5"/><path d="M12 15V3"/>',
    "upload": '<path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><path d="m17 8-5-5-5 5"/><path d="M12 3v12"/>',
    "check": '<path d="m5 12 4 4L19 6"/>',
    "chevron-left": '<path d="m15 18-6-6 6-6"/>',
    "chevron-right": '<path d="m9 18 6-6-6-6"/>',
    "celebration": '<path d="m12 3 1.9 5.8L20 10l-6.1 1.2L12 17l-1.9-5.8L4 10l6.1-1.2Z"/>',
}


def icon(name: str, size: int = 20, color: str = "currentColor", width: float = 1.9) -> str:
    return (
        f'<svg width="{size}" height="{size}" viewBox="0 0 24 24" fill="none" '
        f'stroke="{color}" stroke-width="{width}" stroke-linecap="round" '
        f'stroke-linejoin="round" aria-hidden="true">{ICONS[name]}</svg>'
    )


def cake_logo(size: int = 22, stroke: str = "#FFFBFF") -> str:
    return (
        f'<svg width="{size}" height="{size}" viewBox="0 0 24 24" fill="none" '
        f'stroke="{stroke}" stroke-width="1.8" stroke-linecap="round" '
        f'stroke-linejoin="round" aria-hidden="true">'
        '<path d="M4 21h16"/>'
        '<path d="M5 21v-7.5A2.5 2.5 0 0 1 7.5 11h9a2.5 2.5 0 0 1 2.5 2.5V21"/>'
        '<path d="M5 16.2c1.3 0 1.3 1 2.5 1s1.2-1 2.5-1 1.2 1 2.5 1 1.2-1 2.5-1 1.2 1 2.5 1 1.2-1 2.5-1"/>'
        '<path d="M9 11V7M12 11V5.5M15 11V7"/>'
        '<path d="M9 6.8c0 .8-.6 1.4-1.4 1.4M12 5.2c0 .8-.6 1.4-1.4 1.4M15 6.8c0 .8-.6 1.4-1.4 1.4"/>'
        '</svg>'
    )


PLAY_ICON_SVG = """<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 108 108">
  <rect width="108" height="108" fill="#EA1D2C"/>
  <path fill="#FFFBFF" d="M30,58 C30,55.8 31.8,54 34,54 L74,54 C76.2,54 78,55.8 78,58 L78,70 C78,75.5 73.5,80 68,80 L40,80 C34.5,80 30,75.5 30,70 Z" />
  <path fill="#FFFBFF" d="M42,40 L46,40 L46,54 L42,54 Z" />
  <path fill="#FFFBFF" d="M52,40 L56,40 L56,54 L52,54 Z" />
  <path fill="#FFFBFF" d="M62,40 L66,40 L66,54 L62,54 Z" />
  <path fill="#FFFBFF" d="M44,33 m-4,0 a4,4 0 1,0 8,0 a4,4 0 1,0 -8,0" />
  <path fill="#FFFBFF" d="M54,33 m-4,0 a4,4 0 1,0 8,0 a4,4 0 1,0 -8,0" />
  <path fill="#FFFBFF" d="M64,33 m-4,0 a4,4 0 1,0 8,0 a4,4 0 1,0 -8,0" />
  <path fill="none" stroke="#8F0014" stroke-linecap="round" stroke-width="3" d="M36,67 L72,67" />
  <path fill="#8F0014" d="M38,73 m-2.5,0 a2.5,2.5 0 1,0 5,0 a2.5,2.5 0 1,0 -5,0" />
  <path fill="#8F0014" d="M54,73 m-2.5,0 a2.5,2.5 0 1,0 5,0 a2.5,2.5 0 1,0 -5,0" />
  <path fill="#8F0014" d="M70,73 m-2.5,0 a2.5,2.5 0 1,0 5,0 a2.5,2.5 0 1,0 -5,0" />
  <path fill="#FFFBFF" d="M24,85 C24,83.3 25.3,82 27,82 L81,82 C82.7,82 84,83.3 84,85 C84,86.7 82.7,88 81,88 L27,88 C25.3,88 24,86.7 24,85 Z" />
</svg>
"""


FONT_FACES = (
    ("Rubik", "rubik_400.ttf", 400),
    ("Rubik", "rubik_500.ttf", 500),
    ("Rubik", "rubik_600.ttf", 600),
    ("Rubik", "rubik_700.ttf", 700),
    ("Plus Jakarta Sans", "plus_jakarta_sans_400.ttf", 400),
    ("Plus Jakarta Sans", "plus_jakarta_sans_500.ttf", 500),
    ("Plus Jakarta Sans", "plus_jakarta_sans_600.ttf", 600),
    ("Plus Jakarta Sans", "plus_jakarta_sans_700.ttf", 700),
    ("Fira Code", "fira_code_500.ttf", 500),
    ("Fira Code", "fira_code_600.ttf", 600),
)


OUTER_CSS = """
* { box-sizing: border-box; }
html, body { margin: 0; padding: 0; overflow: hidden; }
body {
  background: #FFF8F7;
  font-family: 'Plus Jakarta Sans', sans-serif;
  -webkit-font-smoothing: antialiased;
  text-rendering: geometricPrecision;
}
svg { display: block; }
.canvas {
  position: relative;
  overflow: hidden;
  background:
    radial-gradient(circle at 88% 6%, rgba(230, 24, 42, .15), transparent 32%),
    radial-gradient(circle at 6% 95%, rgba(0, 100, 131, .10), transparent 32%),
    linear-gradient(180deg, #FFF8F7 0%, #FFF0EF 100%);
}
.ring {
  position: absolute;
  border: 2px solid rgba(187, 0, 27, .08);
  border-radius: 50%;
  pointer-events: none;
}
.ring.teal { border-color: rgba(0, 100, 131, .085); }
.brand { position: absolute; display: flex; align-items: center; gap: 14px; }
.brand-mark {
  border-radius: 50%;
  background: #EA1D2C;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 8px 20px rgba(187, 0, 27, .22);
  flex: 0 0 auto;
}
.brand-copy { display: flex; flex-direction: column; justify-content: center; }
.brand-name {
  font-family: 'Rubik', sans-serif; font-weight: 700; color: #291715;
  letter-spacing: -.04em; line-height: 1;
}
.brand-kicker {
  font-weight: 700; color: #926E6B; letter-spacing: .16em; line-height: 1.2;
  margin-top: 7px;
}
.headline {
  position: absolute; font-family: 'Rubik', sans-serif; font-weight: 700;
  color: #291715; letter-spacing: -.055em; line-height: 1.03; white-space: nowrap;
}
.subhead {
  position: absolute; font-weight: 500; color: #5D3F3D; letter-spacing: -.01em;
  white-space: nowrap;
}
.device {
  position: absolute; overflow: hidden; background: #fff;
  box-shadow: 0 34px 80px rgba(41, 23, 21, .18), 0 2px 0 rgba(255,255,255,.8) inset;
  isolation: isolate;
}
.device::after {
  content: ""; position: absolute; inset: 0; pointer-events: none;
  border: 1px solid rgba(146, 110, 107, .20); border-radius: inherit;
}
.app-scale { transform-origin: top left; }
.footer-pill {
  position: absolute; left: 0; display: flex; align-items: center; gap: 10px;
  background: rgba(255, 255, 255, .82); border: 1px solid rgba(231, 188, 185, .70);
  border-radius: 999px; color: #5D3F3D; font-weight: 600; letter-spacing: .01em;
  box-shadow: 0 8px 20px rgba(41, 23, 21, .05); padding: 10px 17px;
}
.footer-pill svg { color: #BB001B; }
"""


APP_CSS = """
.app {
  width: 100%; height: 100%; position: relative; overflow: hidden;
  background: #FFF8F7; color: #291715; font-family: 'Plus Jakarta Sans', sans-serif;
  display: flex; flex-direction: column;
}
.app * { box-sizing: border-box; }
.app-header {
  flex: 0 0 auto; background: #FFFFFF;
  border-bottom: 1px solid rgba(231, 188, 185, .55);
}
.app-header-row {
  display: flex; align-items: center; gap: 8px;
  padding: 8px 10px 8px 16px; min-height: 56px;
}
.app-logo {
  width: 38px; height: 38px; flex: 0 0 auto; border-radius: 50%;
  display: flex; align-items: center; justify-content: center; background: #BB001B;
  box-shadow: 0 2px 4px rgba(187, 0, 27, .16);
}
.app-title-wrap { flex: 1; min-width: 0; }
.app-title {
  font-family: 'Rubik', sans-serif; font-weight: 700; font-size: 20px;
  line-height: 24px; letter-spacing: -.2px;
}
.app-subtitle {
  font-size: 11px; line-height: 14px; font-weight: 600;
  letter-spacing: .25px; color: #5D3F3D;
}
.lang-chip {
  height: 38px; padding: 0 11px; border-radius: 999px;
  display: flex; align-items: center; gap: 5px;
  background: #FFF0EF; color: #BB001B;
  font-size: 12px; font-weight: 600; letter-spacing: .2px;
}
.icon-button {
  width: 40px; height: 40px; flex: 0 0 auto; border-radius: 50%;
  display: flex; align-items: center; justify-content: center;
  background: #FFF0EF; color: #291715;
}
.rail {
  display: flex; align-items: center; gap: 7px;
  padding: 0 16px 10px; overflow: hidden;
}
.filter-chip {
  height: 36px; flex: 0 0 auto; border-radius: 999px;
  display: flex; align-items: center; gap: 6px; padding: 0 12px;
  background: #FFF0EF; color: #291715; font-size: 12px;
  font-weight: 600; letter-spacing: .2px; white-space: nowrap;
}
.filter-chip.selected { background: #BB001B; color: #FFFFFF; }
.filter-dot { width: 6px; height: 6px; border-radius: 50%; background: currentColor; }
.app-body {
  flex: 1; min-height: 0; overflow: hidden;
  padding: 16px 16px 0;
  display: flex; flex-direction: column; gap: 12px;
}
.app-body.with-nav { padding-bottom: 94px; }
.search-row { display: flex; align-items: center; gap: 8px; flex: 0 0 auto; }
.search-field {
  height: 48px; flex: 1; min-width: 0; border-radius: 999px;
  border: 1px solid rgba(231, 188, 185, .80); background: #FFFFFF;
  display: flex; align-items: center; gap: 8px; padding: 0 14px;
  color: #5D3F3D; font-size: 14px; font-weight: 400;
}
.search-field svg { color: #5D3F3D; }
.group-button {
  width: 48px; height: 48px; flex: 0 0 auto; border-radius: 50%;
  display: flex; align-items: center; justify-content: center;
  background: #FFF0EF; color: #291715;
}
.hero {
  position: relative; overflow: hidden; flex: 0 0 auto;
  border-radius: 24px; padding: 20px;
  display: flex; justify-content: space-between; gap: 14px;
  color: #FFFFFF;
  background: linear-gradient(135deg, #BB001B 0%, #E6182A 100%);
  min-height: 142px;
}
.hero::before {
  content: ""; position: absolute; width: 260px; height: 260px; border-radius: 50%;
  right: -70px; top: -130px; background: rgba(255, 255, 255, .08);
}
.hero::after {
  content: ""; position: absolute; width: 210px; height: 210px; border-radius: 50%;
  left: -110px; bottom: -145px; background: rgba(255, 255, 255, .06);
}
.hero-left { position: relative; z-index: 1; min-width: 0; flex: 1; }
.hero-kicker {
  font-size: 11px; line-height: 14px; font-weight: 600; letter-spacing: .25px;
  color: rgba(255,255,255,.85);
}
.hero-name {
  margin-top: 4px; font-family: 'Rubik', sans-serif; font-weight: 700;
  font-size: 24px; line-height: 28px; letter-spacing: -.35px;
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
}
.hero-date {
  margin-top: 2px; font-size: 14px; line-height: 20px;
  color: rgba(255,255,255,.90);
}
.hero-tags { display: flex; gap: 6px; margin-top: 14px; flex-wrap: wrap; }
.hero-tag {
  border-radius: 999px; padding: 4px 10px; background: rgba(255,255,255,.18);
  color: #FFFFFF; font-size: 11px; line-height: 14px; font-weight: 600;
  letter-spacing: .25px;
}
.hero-countdown {
  position: relative; z-index: 1; flex: 0 0 auto; min-width: 78px;
  align-self: flex-start; border-radius: 16px; background: #FFFFFF;
  color: #BB001B; text-align: center; padding: 10px 8px;
}
.hero-countdown .number {
  font-family: 'Fira Code', monospace; font-weight: 600; font-size: 28px;
  line-height: 30px; letter-spacing: -.8px;
}
.hero-countdown .unit {
  margin-top: 1px; font-size: 10px; line-height: 13px; font-weight: 600;
  letter-spacing: .2px;
}
.section-header {
  display: flex; align-items: center; gap: 8px; flex: 0 0 auto;
  padding-top: 4px;
}
.section-title {
  flex: 1; font-family: 'Rubik', sans-serif; font-weight: 700;
  font-size: 20px; line-height: 26px; letter-spacing: -.2px;
}
.section-count {
  border-radius: 999px; background: #FFE9E7; color: #BB001B;
  font-family: 'Fira Code', monospace; font-weight: 600; font-size: 13px;
  line-height: 18px; padding: 4px 10px;
}
.birthday-card {
  flex: 0 0 auto; display: flex; align-items: center; gap: 12px;
  border-radius: 16px; border: 1px solid rgba(231, 188, 185, .55);
  background: #FFFFFF; padding: 14px 16px;
  box-shadow: 0 2px 6px rgba(41, 23, 21, .035);
}
.avatar {
  width: 44px; height: 44px; flex: 0 0 auto; border-radius: 50%;
  background: #FFE9E7; color: #BB001B; display: flex; align-items: center;
  justify-content: center; font-family: 'Rubik', sans-serif; font-weight: 600;
  font-size: 16px;
}
.avatar.urgent { background: #BB001B; color: #FFFFFF; }
.birthday-main { flex: 1; min-width: 0; }
.birthday-name {
  font-size: 16px; line-height: 22px; font-weight: 600; letter-spacing: -.1px;
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
}
.birthday-date { margin-top: 2px; font-size: 14px; line-height: 20px; color: #5D3F3D; }
.birthday-right {
  flex: 0 0 auto; display: flex; flex-direction: column; align-items: flex-end; gap: 6px;
}
.countdown-pill {
  border-radius: 999px; background: #FFE9E7; color: #BB001B;
  font-family: 'Fira Code', monospace; font-weight: 600; font-size: 12px;
  line-height: 18px; padding: 4px 10px; white-space: nowrap;
}
.countdown-pill.urgent { background: #BB001B; color: #FFFFFF; }
.tag-row { display: flex; justify-content: flex-end; gap: 6px; }
.tag-text {
  display: flex; align-items: center; gap: 4px; max-width: 78px;
  color: #5D3F3D; font-size: 11px; line-height: 14px; font-weight: 600;
  letter-spacing: .25px; white-space: nowrap;
}
.tag-text .tag-dot { width: 4px; height: 4px; flex: 0 0 auto; border-radius: 50%; }
.bottom-nav {
  position: absolute; z-index: 3; left: 0; right: 0; bottom: 0; height: 74px;
  background: #FFFFFF; border-radius: 22px 22px 0 0;
  box-shadow: 0 -12px 32px rgba(41, 23, 21, .10);
  display: flex; align-items: center; padding: 0 6px;
}
.nav-item {
  flex: 1; height: 74px; display: flex; flex-direction: column;
  align-items: center; justify-content: center; gap: 3px;
  color: #5D3F3D; font-size: 11px; line-height: 14px; font-weight: 600;
}
.nav-item.active { color: #BB001B; }
.nav-spacer { width: 76px; flex: 0 0 auto; }
.nav-fab {
  position: absolute; left: 50%; top: -20px; transform: translateX(-50%);
  width: 58px; height: 58px; border-radius: 50%; background: #BB001B;
  color: #FFFFFF; display: flex; align-items: center; justify-content: center;
  box-shadow: 0 10px 20px rgba(187, 0, 27, .30);
}
.app-subheader {
  flex: 0 0 auto; background: #FFFFFF;
  border-bottom: 1px solid rgba(231, 188, 185, .55);
}
.subheader-row {
  display: flex; align-items: center; gap: 8px;
  padding: 8px 10px; min-height: 56px;
}
.back-button {
  width: 40px; height: 40px; flex: 0 0 auto; border-radius: 50%;
  background: #FFF0EF; color: #291715; display: flex; align-items: center;
  justify-content: center;
}
.subheader-copy { flex: 1; min-width: 0; }
.subheader-title {
  font-family: 'Rubik', sans-serif; font-weight: 700; font-size: 20px;
  line-height: 26px; letter-spacing: -.2px; white-space: nowrap;
  overflow: hidden; text-overflow: ellipsis;
}
.subheader-subtitle {
  font-size: 11px; line-height: 14px; font-weight: 600;
  letter-spacing: .25px; color: #5D3F3D; white-space: nowrap;
  overflow: hidden; text-overflow: ellipsis;
}
.calendar-card {
  flex: 0 0 auto; border-radius: 24px; border: 1px solid rgba(231, 188, 185, .55);
  background: #FFFFFF; box-shadow: 0 2px 6px rgba(41, 23, 21, .035);
  padding: 14px;
}
.calendar-head { display: flex; align-items: center; gap: 8px; min-height: 40px; }
.calendar-month {
  flex: 1; text-align: center; font-family: 'Rubik', sans-serif;
  font-weight: 700; font-size: 20px; line-height: 26px; letter-spacing: -.2px;
}
.calendar-nav {
  width: 40px; height: 40px; flex: 0 0 auto; border-radius: 50%;
  background: #FFF0EF; color: #291715; display: flex; align-items: center;
  justify-content: center;
}
.weekdays {
  display: grid; grid-template-columns: repeat(7, 1fr); gap: 4px;
  margin: 10px 0 6px; color: #5D3F3D; font-size: 11px; line-height: 14px;
  font-weight: 600; text-align: center; letter-spacing: .25px;
}
.days { display: grid; grid-template-columns: repeat(7, 1fr); gap: 4px; }
.day {
  height: 40px; border-radius: 12px; display: flex; flex-direction: column;
  align-items: center; justify-content: center; gap: 2px;
  color: #291715; font-size: 14px; font-weight: 400; line-height: 18px;
}
.day.has-birthday { background: #FFE9E7; color: #BB001B; font-weight: 600; }
.day.today { border: 1.5px solid #BB001B; }
.day.selected { background: #BB001B; color: #FFFFFF; font-weight: 600; }
.day-dot { width: 4px; height: 4px; border-radius: 50%; background: currentColor; }
.agenda-title {
  flex: 0 0 auto; font-family: 'Rubik', sans-serif; font-weight: 700;
  font-size: 20px; line-height: 26px; letter-spacing: -.2px; padding-top: 4px;
}
.preview-label {
  font-size: 12px; line-height: 16px; font-weight: 600; color: #5D3F3D;
  padding-left: 4px; margin-bottom: -4px;
}
.preview-card {
  flex: 0 0 auto; display: flex; align-items: center; gap: 12px;
  border-radius: 16px; border: 1px solid rgba(231, 188, 185, .55);
  background: #FFFFFF; padding: 14px 16px;
  box-shadow: 0 1px 4px rgba(41, 23, 21, .03);
}
.form-card {
  flex: 0 0 auto; border-radius: 24px; border: 1px solid rgba(231, 188, 185, .55);
  background: #FFFFFF; padding: 14px; display: flex; flex-direction: column;
  gap: 11px;
}
.field-label {
  font-size: 12px; line-height: 16px; font-weight: 600; color: #291715;
}
.field-input {
  width: 100%; height: 50px; margin-top: 6px; border-radius: 12px;
  border: 1px solid #E7BCB9; background: #FFF0EF;
  display: flex; align-items: center; gap: 10px; padding: 0 14px;
  font-size: 15px; line-height: 22px; color: #291715;
}
.field-input.muted { color: #926E6B; }
.field-input svg { color: #5D3F3D; }
.tags-head { display: flex; align-items: center; gap: 8px; }
.tags-head .field-label { flex: 1; }
.selected-count { font-size: 11px; line-height: 14px; font-weight: 600; color: #5D3F3D; }
.tag-chips { display: flex; flex-wrap: wrap; gap: 7px; margin-top: 7px; }
.tag-chip {
  height: 32px; display: flex; align-items: center; gap: 4px;
  padding: 0 10px; border-radius: 999px; border: 1px solid #E7BCB9;
  background: #FFF0EF; color: #291715; font-size: 11px; line-height: 14px;
  font-weight: 600; letter-spacing: .25px;
}
.tag-chip.selected { border-color: #BB001B; background: #BB001B; color: #FFFFFF; }
.new-tag-row { display: flex; gap: 8px; align-items: center; }
.new-tag-field {
  flex: 1; height: 42px; border-radius: 12px; border: 1px solid #E7BCB9;
  background: #FFF0EF; padding: 0 12px; color: #926E6B;
  display: flex; align-items: center; font-size: 14px;
}
.form-actions { display: flex; gap: 8px; margin-top: 1px; }
.btn {
  height: 48px; border-radius: 999px; display: flex; align-items: center;
  justify-content: center; gap: 7px; font-size: 13px; font-weight: 700;
  letter-spacing: .1px;
}
.btn.secondary { flex: 1; border: 1px solid #E7BCB9; color: #291715; background: #FFFFFF; }
.btn.primary { flex: 2; background: #BB001B; color: #FFFFFF; }
.intro-card {
  flex: 0 0 auto; display: flex; gap: 14px; align-items: flex-start;
  border-radius: 24px; border: 1px solid rgba(231, 188, 185, .55);
  background: #FFF0EF; padding: 16px;
}
.intro-icon {
  width: 44px; height: 44px; flex: 0 0 auto; border-radius: 50%;
  background: rgba(187, 0, 27, .10); color: #BB001B;
  display: flex; align-items: center; justify-content: center;
}
.intro-copy { flex: 1; font-size: 14px; line-height: 20px; color: #291715; }
.action-card {
  flex: 0 0 auto; border-radius: 24px; border: 1px solid rgba(231, 188, 185, .55);
  background: #FFFFFF; padding: 16px; box-shadow: 0 1px 4px rgba(41, 23, 21, .03);
}
.action-head { display: flex; align-items: flex-start; gap: 14px; }
.action-icon {
  width: 44px; height: 44px; flex: 0 0 auto; border-radius: 50%;
  background: rgba(187, 0, 27, .10); color: #BB001B;
  display: flex; align-items: center; justify-content: center;
}
.action-copy { flex: 1; }
.action-title {
  font-family: 'Rubik', sans-serif; font-weight: 700; font-size: 18px;
  line-height: 24px; letter-spacing: -.1px;
}
.action-body { margin-top: 4px; font-size: 14px; line-height: 20px; color: #5D3F3D; }
.action-button { margin-top: 14px; }
.action-button.secondary {
  background: #FFF0EF; color: #291715; border: 1px solid #E7BCB9;
}
.format-card {
  flex: 0 0 auto; border-radius: 24px; border: 1px solid rgba(231, 188, 185, .55);
  background: #FFFFFF; padding: 16px;
}
.format-title { font-size: 16px; line-height: 22px; font-weight: 600; }
.format-body { margin-top: 5px; font-size: 14px; line-height: 20px; color: #5D3F3D; }
.format-code {
  margin-top: 10px; border-radius: 12px; background: #FFF0EF; padding: 10px;
  font-family: 'Fira Code', monospace; font-weight: 500; font-size: 11px;
  line-height: 17px; color: #291715; white-space: pre-wrap;
}
.privacy-entry {
  flex: 0 0 auto; display: flex; align-items: center; gap: 10px;
  border-radius: 24px; border: 1px solid rgba(231, 188, 185, .55);
  background: #FFFFFF; padding: 13px 16px;
}
.privacy-entry .intro-icon { width: 40px; height: 40px; }
.privacy-copy { flex: 1; }
.privacy-title { font-size: 16px; line-height: 22px; font-weight: 600; }
.privacy-subtitle { font-size: 12px; line-height: 16px; color: #5D3F3D; }
.chevron { color: #5D3F3D; }
.phone-app .app-body { gap: 7px; }
.phone-app .hero { min-height: 126px; padding: 16px; }
.phone-app .birthday-card { padding: 9px 14px; }
.phone-app .section-header { padding-top: 1px; }
.phone-app .rail { gap: 5px; }
.phone-app .filter-chip { padding: 0 9px; }
.phone-app .intro-card { padding: 13px; }
.phone-app .action-card { padding: 13px; }
.phone-app .action-button { margin-top: 10px; }
.phone-app .bottom-nav { height: 70px; }
.phone-app .nav-item { height: 70px; }
"""


def tag_label(locale: str, key: str) -> str:
    return TAGS[key][locale]


def tag_color(key: str) -> str:
    return TAGS[key]["color"]


def format_month_day(locale: str, born: date) -> str:
    if locale == "pt-BR":
        months = ("jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez")
        return f"{born.day} de {months[born.month - 1]}"
    months = ("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    return f"{months[born.month - 1]} {born.day}"


def format_full_date(locale: str, born: date) -> str:
    if locale == "pt-BR":
        return f"{born.day:02d}/{born.month:02d}/{born.year:04d}"
    months = (
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )
    return f"{months[born.month - 1][:3]} {born.day}, {born.year}"


def countdown_short(locale: str, days: int) -> str:
    ui = UI[locale]
    if days == 0:
        return ui["days_short"].format(n=0)
    return ui["days_short"].format(n=days)


def initial_of(name: str) -> str:
    return name.strip()[:1].upper()


@lru_cache(maxsize=16)
def font_data_url(file_name: str) -> str:
    payload = base64.b64encode((FONT_DIR / file_name).read_bytes()).decode("ascii")
    return f"data:font/ttf;base64,{payload}"


@lru_cache(maxsize=1)
def font_css() -> str:
    rules = []
    for family, file_name, weight in FONT_FACES:
        rules.append(
            "@font-face {"
            f"font-family:'{family}';font-style:normal;font-weight:{weight};"
            f"src:url({font_data_url(file_name)}) format('truetype');font-display:block;"
            "}"
        )
    return "\n".join(rules)


def tag_text(locale: str, key: str) -> str:
    return (
        f'<span class="tag-text"><span class="tag-dot" style="background:{tag_color(key)}"></span>'
        f"{html.escape(tag_label(locale, key))}</span>"
    )


def filter_chip(label: str, selected: bool = False, dot_color: str | None = None) -> str:
    dot = (
        f'<span class="filter-dot" style="background:{dot_color}"></span>'
        if dot_color
        else ""
    )
    return (
        f'<div class="filter-chip{" selected" if selected else ""}">'
        f"{dot}<span>{html.escape(label)}</span></div>"
    )


def rail(locale: str) -> str:
    ui = UI[locale]
    chips = [filter_chip(ui["filter_all"], selected=True)]
    chips.extend(filter_chip(tag_label(locale, key), dot_color=tag_color(key)) for key in TAGS)
    return '<div class="rail">' + "".join(chips) + "</div>"


def app_header(locale: str, subtitle: str) -> str:
    return f"""
    <div class="app-header">
      <div class="app-header-row">
        <div class="app-logo">{cake_logo(22)}</div>
        <div class="app-title-wrap">
          <div class="app-title">Happi</div>
          <div class="app-subtitle">{html.escape(subtitle)}</div>
        </div>
        <div class="lang-chip">{icon("globe", 16)}{html.escape(UI[locale]["language"])}</div>
        <div class="icon-button">{icon("tag", 20)}</div>
        <div class="icon-button">{icon("transfer", 20)}</div>
      </div>
      {rail(locale)}
    </div>
    """


def app_subheader(locale: str, title: str, subtitle: str) -> str:
    return f"""
    <div class="app-subheader">
      <div class="subheader-row">
        <div class="back-button">{icon("back", 20)}</div>
        <div class="subheader-copy">
          <div class="subheader-title">{html.escape(title)}</div>
          <div class="subheader-subtitle">{html.escape(subtitle)}</div>
        </div>
        <div class="lang-chip">{icon("globe", 16)}{html.escape(UI[locale]["language"])}</div>
      </div>
    </div>
    """


def bottom_nav(locale: str, active: str) -> str:
    ui = UI[locale]
    upcoming_active = active == "upcoming"
    calendar_active = active == "calendar"

    def item(label: str, active_state: bool, icon_name: str) -> str:
        return (
            f'<div class="nav-item{" active" if active_state else ""}">'
            f"{icon(icon_name, 24)}<span>{html.escape(label)}</span></div>"
        )

    return f"""
    <div class="bottom-nav">
      {item(ui["nav_upcoming"], upcoming_active, "celebration")}
      <div class="nav-spacer"></div>
      {item(ui["nav_calendar"], calendar_active, "calendar")}
      <div class="nav-fab">{icon("plus", 28)}</div>
    </div>
    """


def birthday_card(locale: str, birthday: Birthday) -> str:
    urgent = birthday.days <= 3
    tags = "".join(tag_text(locale, key) for key in birthday.tags[:2])
    return f"""
    <div class="birthday-card">
      <div class="avatar{" urgent" if urgent else ""}">{html.escape(initial_of(birthday.name))}</div>
      <div class="birthday-main">
        <div class="birthday-name">{html.escape(birthday.name)}</div>
        <div class="birthday-date">{html.escape(format_month_day(locale, birthday.born))}</div>
      </div>
      <div class="birthday-right">
        <div class="countdown-pill{" urgent" if urgent else ""}">{html.escape(countdown_short(locale, birthday.days))}</div>
        <div class="tag-row">{tags}</div>
      </div>
    </div>
    """


def hero_card(locale: str, birthday: Birthday) -> str:
    tags = "".join(
        f'<span class="hero-tag">{html.escape(tag_label(locale, key))}</span>'
        for key in birthday.tags[:2]
    )
    return f"""
    <div class="hero">
      <div class="hero-left">
        <div class="hero-kicker">{html.escape(UI[locale]["title_next_birthday"])}</div>
        <div class="hero-name">{html.escape(birthday.name)}</div>
        <div class="hero-date">{html.escape(format_month_day(locale, birthday.born))}</div>
        <div class="hero-tags">{tags}</div>
      </div>
      <div class="hero-countdown">
        <div class="number">{birthday.days}</div>
        <div class="unit">{html.escape(UI[locale]["days_unit"])}</div>
      </div>
    </div>
    """


def screen_upcoming(locale: str, device: Device) -> str:
    ui = UI[locale]
    card_count = 3 if device.key == "phone" else 5
    cards = "".join(birthday_card(locale, item) for item in BIRTHDAYS[1:1 + card_count])
    return f"""
    <div class="app phone-app">
      {app_header(locale, ui["subtitle_upcoming"])}
      <div class="app-body with-nav">
        <div class="search-row">
          <div class="search-field">{icon("search", 20)}<span>{html.escape(ui["search"])}</span></div>
          <div class="group-button">{icon("group", 20)}</div>
        </div>
        {hero_card(locale, BIRTHDAYS[0])}
        <div class="section-header">
          <div class="section-title">{html.escape(ui["title_upcoming"])}</div>
          <div class="section-count">{len(BIRTHDAYS)}</div>
        </div>
        {cards}
      </div>
      {bottom_nav(locale, "upcoming")}
    </div>
    """


def month_cells(year: int, month: int) -> list[list[int | None]]:
    first_weekday, days_in_month = calendar.monthrange(year, month)
    sunday_offset = (first_weekday + 1) % 7
    cells: list[int | None] = [None] * sunday_offset + list(range(1, days_in_month + 1))
    while len(cells) % 7:
        cells.append(None)
    return [cells[index:index + 7] for index in range(0, len(cells), 7)]


def calendar_card(locale: str, agenda: str, selected_day: int | None, agenda_title: str) -> str:
    ui = UI[locale]
    birthday_days = {
        item.born.day for item in BIRTHDAYS
        if item.born.month == CALENDAR_MONTH
    }
    weeks = month_cells(CALENDAR_YEAR, CALENDAR_MONTH)
    day_cells = []
    for week in weeks:
        for day in week:
            classes = ["day"]
            if day is None:
                day_cells.append('<div class="day"></div>')
                continue
            if day in birthday_days:
                classes.append("has-birthday")
            if day == TODAY.day and TODAY.month == CALENDAR_MONTH:
                classes.append("today")
            if day == selected_day:
                classes.append("selected")
            dot = '<span class="day-dot"></span>' if day in birthday_days else ""
            day_cells.append(
                f'<div class="{" ".join(classes)}"><span>{day}</span>{dot}</div>'
            )
    return f"""
    <div class="calendar-card">
      <div class="calendar-head">
        <div class="calendar-nav">{icon("chevron-left", 20)}</div>
        <div class="calendar-month">{html.escape(ui["month_year"])}</div>
        <div class="calendar-nav">{icon("chevron-right", 20)}</div>
      </div>
      <div class="weekdays">{"".join(f"<span>{html.escape(day)}</span>" for day in ui["weekdays"])}</div>
      <div class="days">{"".join(day_cells)}</div>
    </div>
    <div class="agenda-title">{html.escape(agenda_title)}</div>
    {agenda}
    """


def screen_calendar(locale: str, device: Device) -> str:
    ui = UI[locale]
    if device.key == "phone":
        selected_day: int | None = SELECTED_DAY
        agenda_items = (BIRTHDAYS[1],)
        agenda_title = ui["calendar_day"]
    else:
        selected_day = None
        agenda_items = tuple(item for item in BIRTHDAYS if item.born.month == CALENDAR_MONTH)
        agenda_title = ui["calendar_in"]
    agenda = "".join(birthday_card(locale, item) for item in agenda_items)
    return f"""
    <div class="app phone-app">
      {app_header(locale, ui["subtitle_calendar"])}
      <div class="app-body with-nav">
        {calendar_card(locale, agenda, selected_day, agenda_title)}
      </div>
      {bottom_nav(locale, "calendar")}
    </div>
    """


def form_screen(locale: str, device: Device) -> str:
    ui = UI[locale]
    preview = BIRTHDAYS[1]
    selected_tags = ("family", "vip")
    chips = []
    for key in TAGS:
        selected = key in selected_tags
        check = icon("check", 13) if selected else ""
        chips.append(
            f'<div class="tag-chip{" selected" if selected else ""}">{check}'
            f"<span>{html.escape(tag_label(locale, key))}</span></div>"
        )
    return f"""
    <div class="app phone-app">
      {app_subheader(locale, ui["title_new_birthday"], ui["saved_locally"])}
      <div class="app-body">
        <div class="preview-label">{html.escape(ui["preview_card"])}</div>
        <div class="preview-card">
          <div class="avatar urgent">{html.escape(initial_of("Isabela Rocha"))}</div>
          <div class="birthday-main">
            <div class="birthday-name">Isabela Rocha</div>
            <div class="birthday-date">{html.escape(format_month_day(locale, date(1998, 12, 12)))}</div>
          </div>
          <div class="birthday-right">
            <div class="countdown-pill urgent">{html.escape(ui["days_short"].format(n=10))}</div>
            <div class="tag-row">{tag_text(locale, "family")}{tag_text(locale, "vip")}</div>
          </div>
        </div>
        <div class="form-card">
          <div>
            <div class="field-label">{html.escape(ui["name"])}</div>
            <div class="field-input">Isabela Rocha</div>
          </div>
          <div>
            <div class="field-label">{html.escape(ui["date"])}</div>
            <div class="field-input">{icon("calendar", 19)}<span>{html.escape(ui["date_value"])}</span></div>
          </div>
          <div>
            <div class="tags-head">
              <div class="field-label">{html.escape(ui["tags"])}</div>
              <div class="selected-count">{html.escape(ui["selected_tags"])}</div>
            </div>
            <div class="tag-chips">{"".join(chips)}</div>
          </div>
          <div class="new-tag-row">
            <div class="new-tag-field">{html.escape(ui["new_tag_placeholder"])}</div>
            <div class="icon-button">{icon("plus", 20)}</div>
          </div>
          <div class="form-actions">
            <div class="btn secondary">{html.escape(ui["cancel"])}</div>
            <div class="btn primary">{icon("check", 17, "#FFFFFF")}<span>{html.escape(ui["save"])}</span></div>
          </div>
        </div>
      </div>
    </div>
    """


def screen_backup(locale: str, device: Device) -> str:
    ui = UI[locale]
    extra = f"""
        <div class="format-card">
          <div class="format-title">{html.escape(ui["format_title"])}</div>
          <div class="format-body">{html.escape(ui["format_body"])}</div>
          <div class="format-code">{html.escape(ui["format_sample"])}</div>
        </div>
        """
    if device.key == "tablet":
        extra += f"""
        <div class="privacy-entry">
          <div class="intro-icon">{icon("lock", 19)}</div>
          <div class="privacy-copy">
            <div class="privacy-title">{html.escape(ui["privacy_title"])}</div>
            <div class="privacy-subtitle">{html.escape(ui["privacy_subtitle"])}</div>
          </div>
          <div class="chevron">{icon("chevron-right", 20)}</div>
        </div>
        """
    return f"""
    <div class="app phone-app">
      {app_subheader(locale, ui["backup_title"], ui["backup_subtitle"])}
      <div class="app-body">
        <div class="intro-card">
          <div class="intro-icon">{icon("lock", 20)}</div>
          <div class="intro-copy">{html.escape(ui["backup_intro"])}</div>
        </div>
        <div class="action-card">
          <div class="action-head">
            <div class="action-icon">{icon("download", 20)}</div>
            <div class="action-copy">
              <div class="action-title">{html.escape(ui["export_title"])}</div>
              <div class="action-body">{html.escape(ui["export_body"])}</div>
            </div>
          </div>
          <div class="btn primary action-button">{icon("download", 17, "#FFFFFF")}<span>{html.escape(ui["export"])}</span></div>
        </div>
        <div class="action-card">
          <div class="action-head">
            <div class="action-icon">{icon("upload", 20)}</div>
            <div class="action-copy">
              <div class="action-title">{html.escape(ui["import_title"])}</div>
              <div class="action-body">{html.escape(ui["import_body"])}</div>
            </div>
          </div>
          <div class="btn secondary action-button">{icon("upload", 17)}<span>{html.escape(ui["import"])}</span></div>
        </div>
        {extra}
      </div>
    </div>
    """


SCREEN_BUILDERS = {
    "upcoming": screen_upcoming,
    "calendar": screen_calendar,
    "add": form_screen,
    "backup": screen_backup,
}


def app_markup(device: Device, locale: str, screen_key: str) -> str:
    markup = SCREEN_BUILDERS[screen_key](locale, device)
    return markup.replace('class="app phone-app"', f'class="app {device.key}-app"')


def screenshot_html(device: Device, locale: str, screen_key: str) -> str:
    ui = UI[locale]
    headline, subhead = ui["captions"][screen_key]
    app_markup_html = app_markup(device, locale, screen_key)
    device_style = (
        f"left:{device.frame_left}px;top:{device.frame_top}px;"
        f"width:{device.frame_width}px;height:{device.frame_height}px;"
        f"border-radius:{device.frame_radius}px;"
    )
    scale_style = (
        f"width:{device.app_width}px;height:{device.app_height}px;"
        f"transform:scale({device.scale:.8f});"
    )
    brand_mark_style = f"width:{device.brand_mark}px;height:{device.brand_mark}px;"
    ring_size = int(device.width * 0.58)
    ring_size_2 = int(device.width * 0.72)
    footer_icon_size = 17 if device.key == "phone" else 24
    return f"""<!doctype html>
<html lang="{locale}">
<head>
<meta charset="utf-8">
<style>
{font_css()}
{OUTER_CSS}
{APP_CSS}
html, body, .canvas {{ width: {device.width}px; height: {device.height}px; }}
</style>
</head>
<body>
<div class="canvas" style="width:{device.width}px;height:{device.height}px;">
  <div class="ring" style="width:{ring_size}px;height:{ring_size}px;right:{-int(ring_size * .38)}px;top:{-int(ring_size * .30)}px;"></div>
  <div class="ring teal" style="width:{ring_size_2}px;height:{ring_size_2}px;left:{-int(ring_size_2 * .48)}px;bottom:{-int(ring_size_2 * .34)}px;"></div>
  <div class="brand" style="left:{device.brand_left}px;top:{device.brand_top}px;">
    <div class="brand-mark" style="{brand_mark_style}">{cake_logo(int(device.brand_mark * .42))}</div>
    <div class="brand-copy">
      <div class="brand-name" style="font-size:{device.brand_name}px;">Happi</div>
      <div class="brand-kicker" style="font-size:{device.brand_kicker}px;">{html.escape(ui["brand_kicker"])}</div>
    </div>
  </div>
  <div class="headline" style="left:{device.brand_left}px;top:{device.headline_top}px;font-size:{device.headline_size}px;">
    {html.escape(headline)}
  </div>
  <div class="subhead" style="left:{device.brand_left}px;top:{device.sub_top}px;font-size:{device.sub_size}px;">
    {html.escape(subhead)}
  </div>
  <div class="device" style="{device_style}">
    <div class="app-scale" style="{scale_style}">
      {app_markup_html}
    </div>
  </div>
  <div class="footer-pill" style="left:{device.brand_left}px;bottom:{device.footer_bottom}px;font-size:{device.footer_size}px;">
    {icon("lock", footer_icon_size)}<span>{html.escape(ui["footer"])}</span>
  </div>
</div>
</body>
</html>
"""


FEATURE_CSS = """
html, body { margin: 0; padding: 0; width: 1024px; height: 500px; overflow: hidden; background: #BB001B; }
.feature {
  position: relative; width: 1024px; height: 500px; overflow: hidden;
  color: #FFFFFF; font-family: 'Plus Jakarta Sans', sans-serif;
  background:
    radial-gradient(circle at 73% 20%, rgba(255, 255, 255, .18), transparent 28%),
    linear-gradient(115deg, #8F0014 0%, #BB001B 48%, #E6182A 100%);
}
.feature::after {
  content: ""; position: absolute; inset: 0; pointer-events: none;
  background: linear-gradient(180deg, rgba(0,0,0,0) 50%, rgba(52,0,8,.28));
}
.feature-ring { position: absolute; border: 2px solid rgba(255,255,255,.10); border-radius: 50%; }
.feature-brand { position: absolute; z-index: 2; left: 64px; top: 42px; display: flex; align-items: center; gap: 13px; }
.feature-mark {
  width: 50px; height: 50px; border-radius: 50%; background: #FFFBFF;
  display: flex; align-items: center; justify-content: center;
  box-shadow: 0 8px 20px rgba(41,23,21,.18);
}
.feature-brand-name {
  font-family: 'Rubik', sans-serif; font-weight: 700; font-size: 32px;
  line-height: 1; letter-spacing: -.04em;
}
.feature-brand-kicker {
  margin-top: 5px; font-size: 10px; line-height: 13px; font-weight: 700;
  letter-spacing: .19em; color: rgba(255,255,255,.72);
}
.feature-title {
  position: absolute; z-index: 2; left: 64px; top: 124px; width: 590px;
  font-family: 'Rubik', sans-serif; font-weight: 700; font-size: 58px;
  line-height: 1.0; letter-spacing: -.055em; white-space: pre-line;
}
.feature-sub {
  position: absolute; z-index: 2; left: 64px; top: 266px; width: 570px;
  font-size: 20px; line-height: 1.45; font-weight: 500;
  color: rgba(255,255,255,.88); white-space: pre-line;
}
.feature-pill {
  position: absolute; z-index: 2; left: 64px; bottom: 38px;
  display: flex; align-items: center; gap: 8px;
  padding: 10px 15px; border-radius: 999px;
  background: rgba(255,255,255,.14); border: 1px solid rgba(255,255,255,.25);
  color: rgba(255,255,255,.94); font-size: 14px; font-weight: 600;
  letter-spacing: .01em;
}
.feature-phone {
  position: absolute; z-index: 2; top: 12px; right: 60px;
  width: 300px; height: 470px; border-radius: 38px; overflow: hidden;
  background: #FFFFFF; border: 1px solid rgba(255,255,255,.55);
  box-shadow: 0 30px 70px rgba(41,23,21,.32);
  transform: rotate(3deg);
}
.feature-phone-inner { width: 100%; height: 100%; overflow: hidden; border-radius: inherit; }
.feature-scale { width: 360px; height: 564px; transform: scale(0.83333333); transform-origin: top left; }
"""


def feature_graphic_html(locale: str) -> str:
    if locale == "pt-BR":
        title = "Nunca perca\num aniversário."
        subtitle = "Contagens, calendário e tags.\nTudo no seu aparelho."
    else:
        title = "Never miss\na birthday."
        subtitle = "Countdowns, calendar and tags.\nAll on your device."
    app = screen_upcoming(locale, DEVICES["phone"])
    return f"""<!doctype html>
<html lang="{locale}">
<head><meta charset="utf-8"><style>
{font_css()}
{APP_CSS}
{FEATURE_CSS}
</style></head>
<body>
<div class="feature">
  <div class="feature-ring" style="width:430px;height:430px;right:-120px;top:-150px;"></div>
  <div class="feature-ring" style="width:300px;height:300px;left:-130px;bottom:-185px;border-color:rgba(255,255,255,.07);"></div>
  <div class="feature-brand">
    <div class="feature-mark">{cake_logo(28, "#BB001B")}</div>
    <div>
      <div class="feature-brand-name">Happi</div>
      <div class="feature-brand-kicker">{html.escape(UI[locale]["brand_kicker"])}</div>
    </div>
  </div>
  <div class="feature-title">{html.escape(title)}</div>
  <div class="feature-sub">{html.escape(subtitle)}</div>
  <div class="feature-pill">{icon("lock", 16, "#FFFFFF")}<span>{html.escape(UI[locale]["footer"])}</span></div>
  <div class="feature-phone">
    <div class="feature-phone-inner"><div class="feature-scale">{app}</div></div>
  </div>
</div>
</body></html>"""


def icon_html() -> str:
    return f"""<!doctype html>
<html><head><meta charset="utf-8"><style>
html, body {{ margin:0; padding:0; width:512px; height:512px; overflow:hidden; background:#EA1D2C; }}
svg {{ width:512px; height:512px; display:block; }}
</style></head><body>{PLAY_ICON_SVG}</body></html>"""


def find_chrome(explicit: str | None) -> str:
    candidates = []
    if explicit:
        candidates.append(explicit)
    if os.environ.get("CHROME_PATH"):
        candidates.append(os.environ["CHROME_PATH"])
    candidates.extend(
        [
            "google-chrome-stable",
            "google-chrome",
            "chromium",
            "chromium-browser",
        ]
    )
    for candidate in candidates:
        if os.path.sep in candidate:
            path = Path(candidate)
            if path.is_file() and os.access(path, os.X_OK):
                return str(path)
        else:
            found = shutil.which(candidate)
            if found:
                return found
    raise SystemExit(
        "error: Chrome/Chromium not found. Install it, put it in PATH, "
        "or pass --chrome /path/to/chrome."
    )


def render_html(
    chrome: str,
    html_text: str,
    out_path: Path,
    width: int,
    height: int,
    temp_root: Path,
) -> None:
    out_path.parent.mkdir(parents=True, exist_ok=True)
    profile = temp_root / f"chrome-{out_path.stem}-{os.getpid()}"
    profile.mkdir(parents=True, exist_ok=True)
    html_path = temp_root / f"{out_path.stem}.html"
    html_path.write_text(html_text, encoding="utf-8")
    command = [
        chrome,
        "--headless=new",
        "--disable-gpu",
        "--disable-dev-shm-usage",
        "--hide-scrollbars",
        "--no-first-run",
        "--no-default-browser-check",
        "--force-device-scale-factor=1",
        f"--window-size={width},{height}",
        f"--screenshot={out_path}",
        "--virtual-time-budget=1600",
        "--run-all-compositor-stages-before-draw",
        f"--user-data-dir={profile}",
        html_path.as_uri(),
    ]
    if hasattr(os, "geteuid") and os.geteuid() == 0:
        command.insert(1, "--no-sandbox")
    result = subprocess.run(command, capture_output=True, text=True, timeout=90)
    if result.returncode != 0:
        stderr = result.stderr.strip()
        raise RuntimeError(
            f"Chrome failed for {out_path.name} (exit {result.returncode})."
            + (f"\n{stderr}" if stderr else "")
        )
    if not out_path.is_file():
        raise RuntimeError(f"Chrome did not create {out_path}")
    with Image.open(out_path) as image:
        if image.size != (width, height):
            raise RuntimeError(
                f"Unexpected image size for {out_path.name}: {image.size}, expected {(width, height)}"
            )


def publish_file(path: Path) -> None:
    path.chmod(0o644)


def display_path(path: Path) -> str:
    try:
        return str(path.relative_to(ROOT))
    except ValueError:
        return str(path)


def sha256(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def write_manifest(
    output: Path,
    icon_path: Path | None,
    screenshots: dict[str, dict[str, list[Path]]],
    feature_graphics: dict[str, Path],
) -> None:
    manifest = {
        "project": "Happi",
        "generator": "scripts/generate-store-assets.py",
        "icon": None,
        "feature_graphic": {},
        "screenshots": {},
    }
    if icon_path:
        with Image.open(icon_path) as image:
            manifest["icon"] = {
                "path": str(icon_path.relative_to(output)),
                "width": image.width,
                "height": image.height,
                "sha256": sha256(icon_path),
            }
    for locale, path in feature_graphics.items():
        with Image.open(path) as image:
            manifest["feature_graphic"][locale] = {
                "path": str(path.relative_to(output)),
                "width": image.width,
                "height": image.height,
                "sha256": sha256(path),
            }
    for device, locales in screenshots.items():
        manifest["screenshots"][device] = {}
        for locale, paths in locales.items():
            manifest["screenshots"][device][locale] = [
                {
                    "path": str(path.relative_to(output)),
                    "screen": path.stem,
                    "width": PHONE_WIDTH if device == "phone" else TABLET_WIDTH,
                    "height": PHONE_HEIGHT if device == "phone" else TABLET_HEIGHT,
                    "sha256": sha256(path),
                }
                for path in paths
            ]
    manifest_path = output / "manifest.json"
    manifest_path.write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )
    publish_file(manifest_path)


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Generate Happi Play Store icon, feature graphic and localized screenshots.",
    )
    parser.add_argument(
        "--locale",
        choices=("all", "en-US", "pt-BR"),
        default="all",
        help="Locales to generate (default: all).",
    )
    parser.add_argument(
        "--output",
        type=Path,
        default=DEFAULT_OUTPUT,
        help=f"Output directory (default: {DEFAULT_OUTPUT.relative_to(ROOT)}).",
    )
    parser.add_argument(
        "--chrome",
        help="Chrome/Chromium executable (default: discover from PATH/CHROME_PATH).",
    )
    parser.add_argument("--skip-icon", action="store_true", help="Do not regenerate the app icon.")
    parser.add_argument(
        "--skip-feature-graphic",
        action="store_true",
        help="Do not regenerate the 1024x500 feature graphic.",
    )
    parser.add_argument(
        "--skip-screenshots",
        action="store_true",
        help="Do not regenerate screenshots.",
    )
    return parser.parse_args()


def main() -> int:
    args = parse_args()
    output = args.output.expanduser().resolve()
    chrome = find_chrome(args.chrome)
    locales = ("en-US", "pt-BR") if args.locale == "all" else (args.locale,)
    if not FONT_DIR.is_dir():
        raise SystemExit(f"error: font directory not found: {FONT_DIR}")

    screenshots: dict[str, dict[str, list[Path]]] = {}
    feature_graphics: dict[str, Path] = {}
    icon_path: Path | None = None
    with tempfile.TemporaryDirectory(prefix="happi-store-assets-") as temporary:
        temp_root = Path(temporary)
        if not args.skip_icon:
            icon_dir = output / "icon"
            icon_dir.mkdir(parents=True, exist_ok=True)
            svg_path = icon_dir / "happi-icon.svg"
            svg_path.write_text(PLAY_ICON_SVG + "\n", encoding="utf-8")
            publish_file(svg_path)
            icon_path = icon_dir / "happi-icon-512.png"
            print(f"icon: {display_path(icon_path)}")
            render_html(chrome, icon_html(), icon_path, 512, 512, temp_root)
            with Image.open(icon_path) as image:
                image.convert("RGBA").save(icon_path, "PNG", optimize=True)
            publish_file(icon_path)
            print(f"  {icon_path.stat().st_size / 1024:.0f} KiB")

        if not args.skip_feature_graphic:
            feature_dir = output / "feature-graphic"
            feature_dir.mkdir(parents=True, exist_ok=True)
            for locale in locales:
                out_path = feature_dir / f"{locale}-1024x500.png"
                print(f"feature graphic/{locale}: 1024x500")
                render_html(
                    chrome,
                    feature_graphic_html(locale),
                    out_path,
                    FEATURE_WIDTH,
                    FEATURE_HEIGHT,
                    temp_root,
                )
                publish_file(out_path)
                feature_graphics[locale] = out_path

        if not args.skip_screenshots:
            for device_key, device in DEVICES.items():
                screenshots[device_key] = {}
                for locale in locales:
                    screenshots[device_key][locale] = []
                    locale_dir = output / device_key / locale
                    for index, screen_key in enumerate(SCREEN_ORDER, start=1):
                        out_path = locale_dir / f"{SCREEN_FILE_NAMES[screen_key]}.png"
                        print(
                            f"{device_key}/{locale}: "
                            f"{index}/{len(SCREEN_ORDER)} {SCREEN_FILE_NAMES[screen_key]}"
                        )
                        render_html(
                            chrome,
                            screenshot_html(device, locale, screen_key),
                            out_path,
                            device.width,
                            device.height,
                            temp_root,
                        )
                        publish_file(out_path)
                        screenshots[device_key][locale].append(out_path)

    write_manifest(output, icon_path, screenshots, feature_graphics)
    print(f"manifest: {display_path(output / 'manifest.json')}")
    print(f"done: {display_path(output)}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
