# Web Programming Coursework

University coursework from my Web Programming and Scripting Languages courses. Each folder is a separate small project with its own README. Together they go from plain threads and sockets to a full-stack application with a database and login.

| Project | What it demonstrates | Built with |
| --- | --- | --- |
| [01-thread-pool-simulation](01-thread-pool-simulation) | Thread pools, cyclic barriers, locks and task timeouts | Java |
| [02-socket-chat](02-socket-chat) | TCP sockets, a multithreaded server, shared state between clients | Java |
| [03-raw-http-server](03-raw-http-server) | Reading and writing HTTP by hand, two services that call each other | Java, Jackson |
| [04-meal-ordering](04-meal-ordering) | Servlets, sessions, a small annotation-based router built with reflection | Java, embedded Tomcat |
| [05-blog](05-blog) | REST API, SQL, token login, password hashing, a single-page frontend | Java, Jersey, PostgreSQL, React, TypeScript |
| [06-museum-browser](06-museum-browser) | Working with a public REST API, paging and safe DOM updates without a framework | JavaScript, Bootstrap |

## Requirements

- Java 21 and Maven 3.9 for projects 01 to 05
- Node.js 24 and Docker for project 05
- A web browser for project 06

Other versions may work, but these are the ones I tested with.

## Secrets

No passwords or keys are stored in this repository. Projects 04 and 05 read them from environment variables and do not start without them. Each has a `.env.example` file that lists what to fill in.

## About the code

These are learning projects, not production software. Before publishing, I cleaned up the original assignments: English names, bug fixes, a few tests, and secrets moved to environment variables. The interface of the meal ordering app is partly in Serbian, as it was in the assignment.
