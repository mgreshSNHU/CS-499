# CS-499 Computer Science Capstone

**Michael Gresh**  
Southern New Hampshire University  
Bachelor of Science in Computer Science | 2026

[View the ePortfolio](https://mgreshsnhu.github.io/CS-499/) · [Watch the code review](https://mgreshsnhu.github.io/CS-499/code-review.html)

## Overview

This repository brings together three projects from my computer science program at Southern New Hampshire University. Each revisits an earlier course project to demonstrate a different area of computer science.

## Capstone Projects

### 1. Impetus Weight Tracker

![Java](https://img.shields.io/badge/java-%23ED8B00.svg?style=flat-square&logo=openjdk&logoColor=white) ![Android](https://img.shields.io/badge/Android-%233DDC84.svg?style=flat-square&logo=android&logoColor=white) ![SQLite](https://img.shields.io/badge/sqlite-%2307405e.svg?style=flat-square&logo=sqlite&logoColor=white) ![Gradle](https://img.shields.io/badge/Gradle-%2302303A.svg?style=flat-square&logo=Gradle&logoColor=white) ![JUnit 4](https://img.shields.io/badge/JUnit%204-496A3A?style=flat-square)

**Software engineering and design.** Impetus is an Android app for recording weigh-ins and tracking progress toward a goal. I separated the Java app’s interface from its business logic and SQLite data access, migrated existing accounts from plaintext passwords to salted hashes, and added automated tests for app behavior and database upgrades.

[Source code](capstone-projects/software-engineering/impetus/) · [Enhancement write-up](https://mgreshsnhu.github.io/CS-499/impetus.html)

### 2. ABCU Course Planner

![C++](https://img.shields.io/badge/c%2B%2B-%2300599C.svg?style=flat-square&logo=cplusplus&logoColor=white) ![CSV](https://img.shields.io/badge/CSV-526175?style=flat-square) ![Python](https://img.shields.io/badge/python-%233670A0.svg?style=flat-square&logo=python&logoColor=ffdd54)

**Algorithms and data structures.** Originally built for CS-300, this C++ application loads course data from CSV and stores it in a binary search tree. I added a directed graph to model prerequisites, depth-first search to detect cycles, and topological sorting to generate a valid course completion order. Python tests exercise the compiled application.

[Source code](capstone-projects/algorithms/course-planner/) · [Enhancement write-up](https://mgreshsnhu.github.io/CS-499/course-planner.html)

### 3. Animal Shelter Dashboard

![Python](https://img.shields.io/badge/python-%233670A0.svg?style=flat-square&logo=python&logoColor=ffdd54) ![MongoDB](https://img.shields.io/badge/MongoDB-%234ea94b.svg?style=flat-square&logo=mongodb&logoColor=white) ![Jupyter Notebook](https://img.shields.io/badge/jupyter-%23FA0F00.svg?style=flat-square&logo=jupyter&logoColor=white) ![Dash](https://img.shields.io/badge/dash-%23008DE4.svg?style=flat-square&logo=dash&logoColor=white) ![Pandas](https://img.shields.io/badge/Pandas-%23150458.svg?style=flat-square&logo=pandas&logoColor=white) ![Plotly](https://img.shields.io/badge/plotly-%237A76FF.svg?style=flat-square&logo=plotly&logoColor=white)

**Databases.** Originally built for CS-340, this dashboard uses PyMongo to query shelter records, pandas to handle tabular data, and Dash and Plotly to display interactive results in a Jupyter notebook. The capstone enhancement focuses on query validation, indexing, and performance.

[Source code](capstone-projects/databases/animal-shelter/) · Enhancement pending publication

## ePortfolio

![GitHub Pages](https://img.shields.io/badge/github_pages-%23222222.svg?style=flat-square&logo=githubpages&logoColor=white&logoSize=auto) ![HTML5](https://img.shields.io/badge/html5-%23E34F26.svg?style=flat-square&logo=html5&logoColor=white) ![CSS](https://img.shields.io/badge/css-%23663399.svg?style=flat-square&logo=css&logoColor=white) ![JavaScript](https://img.shields.io/badge/javascript-%23323330.svg?style=flat-square&logo=javascript&logoColor=%23F7DF1E)

The ePortfolio is built with HTML, CSS, and JavaScript and hosted on GitHub Pages. It brings together the recorded code review, its transcript, and the published enhancement write-ups.

## License

This repository is licensed under the [MIT License](LICENSE). Third-party and course-provided materials remain subject to their applicable terms.
