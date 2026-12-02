"""Собирает отчёт о модульных тестах и покрытии Kover."""

from build_design_system import build_document


if __name__ == "__main__":
    build_document(
        stem="26-kover-coverage",
        footer_title="Покрытие Kover",
        title="Модульные тесты и покрытие Kover",
        subject="Практика 26",
        widths={"Область": [4.5, 2.5, 5.0, 5.0]},
    )
