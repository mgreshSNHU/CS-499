#!/usr/bin/env python3
"""Behavior tests for the compiled C++ Course Planner."""

from pathlib import Path
import re
import subprocess
import sys
import tempfile


def run_program(executable, commands):
    result = subprocess.run(
        [str(executable)],
        input="\n".join(commands) + "\n",
        text=True,
        capture_output=True,
        timeout=5,
    )
    if result.returncode != 0:
        raise AssertionError(
            f"Program exited with {result.returncode}:\n{result.stderr}"
        )
    return result.stdout


def require(condition, message):
    if not condition:
        raise AssertionError(message)


def verify_sequence(output, rows):
    """Check completeness, uniqueness, and every prerequisite edge."""
    heading = "Valid course completion sequence:"
    require(output.count(heading) == 1, "Expected one sequence")

    sequence_output = output.split(heading, 1)[1]
    sequence_output = sequence_output.split(
        "1. Load Data Structure.", 1
    )[0]

    entries = re.findall(
        r"^\s*(\d+)\.\s+([^,\s]+),[^\n]*$",
        sequence_output,
        flags=re.MULTILINE,
    )
    numbers = [int(number) for number, _ in entries]
    sequence = [course for _, course in entries]
    expected = {row[0] for row in rows}

    require(
        numbers == list(range(1, len(rows) + 1)),
        "Incorrect sequence numbering or course count",
    )
    require(len(sequence) == len(set(sequence)), "Duplicate courses")
    require(set(sequence) == expected, "Missing or unexpected courses")

    position = {course: index for index, course in enumerate(sequence)}
    for row in rows:
        for prerequisite in row[2:]:
            if prerequisite:
                require(
                    position[prerequisite] < position[row[0]],
                    f"{prerequisite} must precede {row[0]}",
                )


def main():
    if len(sys.argv) != 2:
        raise SystemExit(
            "Usage: python3 test_course_planner.py /path/to/executable"
        )

    executable = Path(sys.argv[1]).resolve()
    require(executable.is_file(), "Executable does not exist")

    valid_cases = {
        "single course": [
            ("CS100", "Introduction"),
        ],
        "chain against identifier order": [
            ("CS100", "Advanced", "CS200"),
            ("CS200", "Intermediate", "CS300"),
            ("CS300", "Introduction"),
        ],
        "branching prerequisites": [
            ("CS400", "Capstone", "CS200", "CS300"),
            ("CS300", "Branch B", "CS100"),
            ("CS200", "Branch A", "CS100"),
            ("CS100", "Foundation"),
        ],
        "disconnected components and isolated course": [
            ("CS100", "Advanced", "CS200"),
            ("CS200", "Foundation"),
            ("MATH200", "Advanced Math", "MATH100"),
            ("MATH100", "Foundation Math"),
            ("ART100", "Art"),
        ],
    }

    invalid_cases = {
        "missing reference": (
            [("CS100", "Introduction", "CS999")],
            'prerequisite "CS999" not found in file',
        ),
        "self-loop": (
            [("CS100", "Introduction", "CS100")],
            "circular prerequisites detected",
        ),
        "multi-course cycle": (
            [
                ("CS100", "First", "CS200"),
                ("CS200", "Second", "CS300"),
                ("CS300", "Third", "CS100"),
            ],
            "circular prerequisites detected",
        ),
        "cycle in disconnected component": (
            [
                ("CS100", "Independent"),
                ("CS200", "Second", "CS300"),
                ("CS300", "Third", "CS200"),
            ],
            "circular prerequisites detected",
        ),
        "duplicate normalized identifier": (
            [("CS100", "First"), ("cs100", "Second")],
            "duplicate courseNumber",
        ),
        "blank title": (
            [("CS100", "", "CS100")],
            "courseNumber and courseTitle cannot be blank",
        ),
        "empty file": (
            [],
            "no courses found in file",
        ),
    }

    passed = 0

    def report(name):
        nonlocal passed
        passed += 1
        print(f"PASS: {name}")

    with tempfile.TemporaryDirectory(prefix="cs499-tests-") as directory:
        root = Path(directory)

        def write_csv(name, rows):
            path = root / name
            path.write_text(
                "".join(",".join(row) + "\n" for row in rows),
                encoding="utf-8",
            )
            return str(path)

        output = run_program(executable, ["4", "9"])
        require("Please load data first" in output, "Missing load guard")
        require(
            "Valid course completion sequence:" not in output,
            "Sequence printed before loading",
        )
        report("sequence requires loaded data")

        for index, (name, rows) in enumerate(valid_cases.items()):
            path = write_csv(f"valid-{index}.csv", rows)
            output = run_program(executable, ["1", path, "4", "9"])
            require(
                "Courses loaded successfully." in output,
                f"{name}: valid file rejected",
            )
            verify_sequence(output, rows)
            report(name)

        for index, (name, (rows, error)) in enumerate(
            invalid_cases.items()
        ):
            path = write_csv(f"invalid-{index}.csv", rows)
            output = run_program(executable, ["1", path, "n", "4", "9"])
            require(error in output, f"{name}: expected error missing")
            require(
                "Courses loaded successfully." not in output,
                f"{name}: invalid file accepted",
            )
            require(
                "Valid course completion sequence:" not in output,
                f"{name}: invalid sequence displayed",
            )
            report(name)

        original_rows = valid_cases["branching prerequisites"]
        original = write_csv("original.csv", original_rows)

        # Every validation failure must preserve both catalog and sequence.
        for index, (name, (rows, error)) in enumerate(
            invalid_cases.items()
        ):
            invalid = write_csv(f"reload-{index}.csv", rows)
            output = run_program(
                executable,
                ["1", original, "1", invalid, "n",
                 "4", "3", "CS400", "9"],
            )
            require(error in output, f"{name}: reload error missing")
            verify_sequence(output, original_rows)
            require(
                "CS400, Capstone\nPrerequisites: CS200, CS300" in output,
                f"{name}: original catalog unavailable after rejection",
            )
            report(f"preserve loaded data after {name}")

        replacement_rows = [("BIO100", "Biology")]
        replacement = write_csv("replacement.csv", replacement_rows)
        output = run_program(
            executable,
            ["1", original, "1", replacement, "4", "3", "CS400", "9"],
        )
        verify_sequence(output, replacement_rows)
        require(
            "Course not found." in output,
            "Successful reload retained an obsolete course",
        )
        report("successful reload replaces catalog and sequence")

    print(f"\nAll {passed} tests passed.")


if __name__ == "__main__":
    main()