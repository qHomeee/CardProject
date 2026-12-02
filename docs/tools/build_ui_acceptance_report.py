"""Собирает отчёт о проверке экранов и полного сценария Android."""

from build_design_system import build_document


if __name__ == "__main__":
    build_document(
        stem="27-android-ui-acceptance",
        footer_title="Проверка экранов",
        title="Проверка экранов и полного сценария Android",
        subject="Практика 27",
        widths={"Экран": [3.65, 6.6, 6.75]},
    )
