ALTER TABLE deployment ADD COLUMN health_check_path VARCHAR(255) NOT NULL DEFAULT '/';
ALTER TABLE deployment ADD COLUMN health_check_port INTEGER;
ALTER TABLE deployment ADD COLUMN metrics_path    VARCHAR(255);
