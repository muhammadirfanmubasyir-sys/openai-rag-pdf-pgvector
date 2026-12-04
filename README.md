# OpenAI RAG with Pgvector and PDF

A Retrieval-Augmented Generation (RAG) demo built with **Spring AI**. It embeds the *Spring Boot Reference Documentation* PDF into **PostgreSQL + pgvector**, then answers natural-language questions about it using **OpenAI GPT-4**.

## How it works

1. **Ingest** — On startup, `DataLoader` checks the `vector_store` table. If empty, it reads `src/main/resources/spring-boot.pdf` one page at a time, splits it into 500-token chunks (`TokenTextSplitter`), embeds each chunk (OpenAI, 1536 dimensions), and stores the vectors in pgvector.
2. **Retrieve** — `PgVectorPDFController` runs a similarity search (top 7, cosine distance, HNSW index) against the vector store for the incoming question.
3. **Generate** — The retrieved chunks are injected into a prompt and sent to GPT-4, which answers using only that context (or says it doesn't know).

```
question ──► similaritySearch (pgvector) ──► prompt + top 7 chunks ──► GPT-4 ──► answer
```

## Tech stack

| Component | Version |
|---|---|
| Java | 25 |
| Spring Boot | 4.0.6 |
| Spring AI | 2.0.0-M7 (BOM) |
| Spring AI starters | OpenAI model, Pgvector vector store, PDF document reader |
| PostgreSQL | 16 + `pgvector` extension (Docker) |
| Vector index | HNSW, cosine distance, 1536 dimensions |

## Project structure

```
src/main/java/com/irfan/mubasyir/pgvector_rag/
├── RagApplication.java        # Entry point
├── DataLoader.java            # One-time PDF ingestion on startup
├── RagConfig.java             # TokenTextSplitter bean (chunk size 500)
└── PgVectorPDFController.java # GET / — RAG query endpoint

src/main/resources/
├── application.yaml           # Datasource, OpenAI, pgvector config
├── schema.sql                 # vector_store table + HNSW index
└── spring-boot.pdf            # Source document (~18 MB)
```

## Prerequisites

- Java 25+
- Maven (or the included `mvnw` wrapper)
- Docker (for pgvector)
- An OpenAI API key

## Getting started

**1. Start PostgreSQL with pgvector** (runs on port `5555`):

```bash
docker compose up -d
```

**2. Set your OpenAI API key**:

```bash
# Windows (PowerShell)
$env:OPENAI_API_KEY = "sk-..."

# Linux / macOS
export OPENAI_API_KEY=sk-...
```

**3. Run the application**:

```bash
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```

On first start you'll see:

```
Number of records on PG VECTOR STORE: 0
Loading spring boot reference docs
Application is ready to serve the request
```

Subsequent starts skip ingestion (the table already has data). To re-ingest, drop the contents of `vector_store` and restart.

**4. Ask a question**:

```bash
curl "http://localhost:8080/?question=How%20do%20I%20create%20a%20REST%20controller%3F"
```

Or open [http://localhost:8080/?question=List%20all%20chapters%20in%20the%20Spring%20Boot%20Reference%20Documentation](http://localhost:8080/?question=List%20all%20chapters%20in%20the%20Spring%20Boot%20Reference%20Documentation) in a browser. If `question` is omitted, a default question about the documentation's chapters is used.

## Configuration

`src/main/resources/application.yaml`:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5555/postgres-db
    username: admin
    password: password
  ai:
    openai:
      api-key: ${OPENAI_API_KEY}
      chat:
        model: gpt-4
    vectorstore:
      pgvector:
        index-type: HNSW
        distance-type: COSINE_DISTANCE
        dimensions: 1536
```

Tunable knobs:

- **Chunk size** — `RagConfig.java` (`withChunkSize(500)`)
- **Results per query** — `PgVectorPDFController.findSimiliarData()` (`topK(7)`)
- **Source document** — `DataLoader.java` (`classpath:/spring-boot.pdf`)
- **Prompt** — inline in `PgVectorPDFController`

## Database schema

Created by `schema.sql` (auto-run by Spring on startup):

```sql
CREATE TABLE vector_store (
    id uuid DEFAULT uuid_generate_v4() PRIMARY KEY,
    content text,
    metadata json,
    embedding vector(1536)
);

CREATE INDEX ON vector_store USING HNSW (embedding vector_cosine_ops);
```

## Troubleshooting

- **`OPENAI_API_KEY` not set** — the app fails at startup or on the first query; export the variable before running.
- **Connection refused on port 5555** — make sure `docker compose up -d` succeeded and the `pgvector` container is healthy.
- **Empty answers / "I don't know"** — verify ingestion happened (`SELECT COUNT(*) FROM vector_store;`) and that your question is about the Spring Boot documentation.
- **Stale data after changing the PDF or chunking** — `TRUNCATE vector_store;` and restart the app.
