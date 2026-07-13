# TrueRecord

<p align="center">
  <img src="docs/images/logo.png" alt="TrueRecord Logo" width="180"/>
</p>

<h3 align="center">
Enterprise Data Quality & Identity Resolution Platform
</h3>

<p align="center">
One Truth. One Record.
</p>

---

## 📖 Overview

**TrueRecord** is a modern, enterprise-grade **Data Quality Platform** built to help organizations identify, review, merge, and manage duplicate records across multiple data sources.

It provides a configurable deduplication engine capable of connecting to platforms such as **KoboCollect**, **CommCare**, **Google Sheets**, **CSV**, **Excel**, **Databases**, and **REST APIs**.

Unlike traditional deduplication tools, TrueRecord provides an end-to-end workflow that includes:

- Data ingestion
- Data validation
- Record matching
- AI-assisted duplicate detection
- Photo matching
- Human review
- Record merging
- Unique ID generation
- Audit logging
- Reporting
- Synchronization back to source systems

TrueRecord is designed as a **multi-tenant Platform-as-a-Service (PaaS)** that can also be deployed on-premises for enterprise customers.

---

# 🎯 Vision

To become the world's leading **Open Enterprise Data Quality Platform** that enables governments, NGOs, healthcare organizations, and enterprises to maintain accurate, trusted, and duplicate-free data.

---

# 🌍 Problem Statement

Organizations often collect data from multiple systems:

- KoboCollect
- CommCare
- ODK
- Google Sheets
- Excel
- CSV
- DHIS2
- OpenMRS
- Custom applications

Over time these systems accumulate:

- Duplicate records
- Misspelled names
- Multiple IDs for one person
- Missing information
- Invalid phone numbers
- Duplicate photos
- Inconsistent demographic data

These issues affect:

- Reporting
- Decision making
- Funding
- Healthcare delivery
- Research
- Monitoring & Evaluation
- National Registries

TrueRecord solves these problems.

---

# 🚀 Features

## Data Connectors

Supports importing and synchronizing data from:

- KoboCollect
- CommCare
- Google Sheets
- CSV
- Excel (XLSX)
- JSON
- XML
- REST APIs
- PostgreSQL
- MySQL
- SQL Server
- Oracle
- DHIS2
- OpenMRS
- FHIR Servers
- FTP
- Amazon S3
- Azure Blob Storage

---

## Smart Data Import

Features include:

- Drag & Drop Upload
- Dataset Preview
- Automatic Column Detection
- Schema Detection
- Data Type Detection
- Encoding Detection
- Validation
- Duplicate Preview
- Missing Value Detection

---

## Configurable Matching Rules

Users can select which columns should be used during deduplication.

Example

| Field | Weight |
|---------|--------|
| First Name | 30% |
| Last Name | 30% |
| DOB | 20% |
| Phone | 20% |

Additional fields

- Email
- Facility
- GPS
- Gender
- Address
- National ID
- Household ID
- Biometrics
- Photos

---

# 🔍 Deduplication Engine

Supports multiple matching algorithms.

## Exact Matching

- National ID
- Passport
- Phone
- Email
- UUID

---

## Fuzzy Matching

Algorithms

- Levenshtein Distance
- Jaro-Winkler
- Soundex
- Double Metaphone
- Cosine Similarity

---

## Geographic Matching

- Same Household
- Same Village
- Same Community
- GPS Radius
- Distance Matching

---

## Date Matching

- Exact DOB
- Approximate DOB
- Year Only
- Month + Year

---

## Household Matching

Useful for

- Census
- Household Surveys
- Health Programs

---

# 🤖 AI Matching

Future releases include:

- Machine Learning Assisted Matching
- NLP Similarity
- Face Recognition
- Document Matching
- OCR Matching

---

# 📸 Photo Matching

TrueRecord supports intelligent image comparison.

Workflow

```
Upload Images

↓

Extract Face Embeddings

↓

Compare Similarity

↓

Generate Confidence Score

↓

Suggest Possible Matches
```

Technologies

- OpenCV
- ONNX Runtime
- ArcFace
- FaceNet

---

# 👥 Human Review Workflow

Potential duplicates are never deleted automatically.

Every suggested match enters a review queue.

Available actions

- Merge
- Archive
- Delete
- Ignore
- False Positive
- Keep Separate

Every action is audited.

---

# 🆔 Unique ID Generation

Generate:

- UUID
- Sequential IDs
- Facility IDs
- QR Codes
- Barcode IDs
- National IDs
- Organization-specific IDs

Example

```
PID-ABJ-000000001
```

---

# 📊 Reporting

Generate reports for:

- Duplicate Records
- Merged Records
- Archived Records
- Deleted Records
- Active Records
- Data Quality Score
- Duplicate Trends
- User Activity
- Project Statistics

Export formats

- CSV
- Excel
- PDF
- JSON
- API

---

# 🔒 Security

- JWT Authentication
- OAuth2
- Role Based Access Control
- Audit Logs
- Encryption
- API Keys
- Organization Isolation
- Multi-tenancy

---

# 🏢 Multi-Tenant Architecture

```
TrueRecord Cloud

│

├── Organization A
│     ├── Projects
│     ├── Users
│     ├── Licenses
│     └── Datasets
│
├── Organization B
│     ├── Projects
│     ├── Users
│     ├── Licenses
│     └── Datasets
│
└── Organization C
      ├── Projects
      ├── Users
      ├── Licenses
      └── Datasets
```

---

# 🏗 Architecture

```
                    React Frontend
                          │
                          ▼
                 Spring Boot API Gateway
                          │
      ┌───────────────────┼───────────────────┐
      ▼                   ▼                   ▼
 Authentication      Licensing          Workflow Engine
      │                   │                   │
      └───────────────────┼───────────────────┘
                          ▼
                Deduplication Engine
                          │
      ┌───────────────────┼─────────────────────┐
      ▼                   ▼                     ▼
 Connector Engine   Matching Engine     Photo Engine
      │                   │                     │
      └───────────────────┼─────────────────────┘
                          ▼
                    PostgreSQL
                          │
                          ▼
                  Reporting Engine
```

---

# 💻 Technology Stack

## Backend

- Java 21
- Spring Boot
- Spring Security
- Spring Batch
- Spring Data JPA
- Hibernate
- PostgreSQL
- Liquibase
- Redis
- Quartz Scheduler

---

## Frontend

- React
- Material UI
- AG Grid
- React Router
- Chart.js

---

## AI

- OpenCV
- ONNX Runtime
- TensorFlow
- Smile ML

---

## Storage

- MinIO
- Amazon S3
- Azure Blob

---

## DevOps

- Docker
- Docker Compose
- Kubernetes
- GitHub Actions
- Nginx

---

# 🗄 Database

Major entities include:

- Organizations
- Users
- Roles
- Projects
- Datasets
- Records
- Record Values
- Photos
- Face Embeddings
- Matching Rules
- Matching Jobs
- Duplicate Groups
- Review Queue
- Merge History
- Audit Logs
- Licenses
- Notifications
- Reports

---

# 📜 Licensing

TrueRecord supports:

- Community Edition
- Professional Edition
- Enterprise Edition

License options

- Cloud Subscription
- On-Premise
- Offline Activation
- Feature Licensing
- Usage Limits

---

# 📈 Roadmap

## Phase 1

- Authentication
- Licensing
- CSV Import
- Excel Import

---

## Phase 2

- Kobo Connector
- CommCare Connector
- Google Sheets Connector

---

## Phase 3

- Deduplication Engine
- Review Queue
- Merge Workflow

---

## Phase 4

- AI Matching
- Face Recognition
- Smart Suggestions

---

## Phase 5

- REST API
- SDK
- Marketplace
- Plugin System

---

# 🤝 Contributing

We welcome contributions from developers, researchers, and organizations passionate about improving data quality.

Please read our:

- CONTRIBUTING.md
- CODE_OF_CONDUCT.md

before submitting pull requests.

---

# 📄 License

This project is licensed under the **Apache License 2.0**.

See the LICENSE file for details.

---

# 👨‍💻 Author

**Joshua Gabriel**

Software Engineer | Health Informatics | Data Engineering

---

# ⭐ Support the Project

If you find TrueRecord useful:

⭐ Star the repository

🐛 Report issues

💡 Suggest new features

🤝 Contribute code

📢 Share the project

---

<p align="center">

### **TrueRecord**

### **One Truth. One Record.**

Building trusted data for governments, NGOs, healthcare, and enterprises.

</p>
