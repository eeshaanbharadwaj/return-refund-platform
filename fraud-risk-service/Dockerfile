FROM python:3.11-slim AS build

WORKDIR /build
COPY app/requirements.txt ./requirements.txt
RUN pip install --no-cache-dir --prefix=/install -r requirements.txt

FROM python:3.11-slim

WORKDIR /service
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

COPY --from=build /install /usr/local
COPY app ./app
COPY model ./model
COPY training/feature_schema.py ./training/feature_schema.py

RUN groupadd --system appgroup \
    && useradd --system --gid appgroup --home-dir /service --shell /usr/sbin/nologin appuser \
    && chown -R appuser:appgroup /service

USER appuser
EXPOSE 8085
HEALTHCHECK --interval=10s --timeout=5s --start-period=20s --retries=10 \
  CMD curl -f http://localhost:8085/health || exit 1

CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8085"]
