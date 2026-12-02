"""Собирает отчёт о подготовке выпуска Android."""

from build_design_system import build_document


if __name__ == "__main__":
    build_document(
        stem="28-android-release",
        footer_title="Выпуск Android",
        title="Подготовка выпуска Android",
        subject="Практика 28",
        widths={"Параметр": [4.1, 12.9]},
    )
