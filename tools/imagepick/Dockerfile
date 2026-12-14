# The throwaway container of the nightly image scores (image_score_nightly.py builds it as antweb-imagescore:1 when it
# is missing). It reads the image folder read-only, has no network when it runs, and is removed after each chunk.
FROM python:3.12-slim
RUN pip install --no-cache-dir pillow==11.0.0 numpy==2.1.3
WORKDIR /tool
