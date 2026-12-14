# PST Explorer

A free, offline Windows desktop browser for Microsoft Outlook PST archives. Outlook is not required.

## Download

- [Releases](https://github.com/akshafik/PST-Explorer/releases)
- [First successful preview build](https://github.com/akshafik/PST-Explorer/actions/runs/49299829088) (GitHub login may be required for Actions artifacts).

Download the portable ZIP, extract all files (including the bundled runtime), and launch `PSTExplorer.exe` inside the PSTExplorer folder. The executable is unsigned.

## Features

- Multiple archives and folder navigation
- Keyword, sender, date and attachment filters
- Plain-text email preview
- Attachment extraction and CSV export

## Preview limitations

Compilation and packaging passed. Real PST compatibility and Windows GUI behavior still need testing. Search is in memory; large archives may require substantial RAM. Persistent indexing and Ollama integration are planned, not included.

## Build

JDK 21 and Maven: `mvn clean verify`. See the Windows GitHub Actions workflow for packaging. A version tag matching `v*` triggers a preview release build.

## Privacy

Do not upload real PST archives or confidential emails to GitHub issues. The application is designed for local read-only browsing.

See LICENSE for licensing terms.
