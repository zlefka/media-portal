ALTER TABLE videos
    ALTER COLUMN duration_seconds TYPE NUMERIC;

ALTER TABLE podcast_episodes
    ALTER COLUMN duration_seconds TYPE NUMERIC;
