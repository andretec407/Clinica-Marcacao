-- Modelo de dados conforme docs/mer/modelo-entidade-relacionamento.md

CREATE TABLE IF NOT EXISTS users (
  id CHAR(36) PRIMARY KEY,
  name VARCHAR(120) NOT NULL,
  email VARCHAR(180) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  role ENUM('PACIENTE', 'ATENDENTE') NOT NULL DEFAULT 'ATENDENTE',
  active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS patients (
  id CHAR(36) PRIMARY KEY,
  user_id CHAR(36) NOT NULL UNIQUE,
  full_name VARCHAR(120) NOT NULL,
  cpf VARCHAR(14) NOT NULL UNIQUE,
  birth_date DATE NOT NULL,
  email VARCHAR(180) NOT NULL,
  phone VARCHAR(25) NOT NULL,
  payment_type ENUM('PARTICULAR', 'CONVENIO') NOT NULL DEFAULT 'PARTICULAR',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_patients_user FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS ticket_sequences (
  issue_date DATE NOT NULL,
  type ENUM('SP', 'SE', 'SG') NOT NULL,
  next_sequence INT UNSIGNED NOT NULL DEFAULT 1,
  PRIMARY KEY (issue_date, type)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tickets (
  id CHAR(36) PRIMARY KEY,
  number VARCHAR(30) NOT NULL UNIQUE,
  type ENUM('SP', 'SE', 'SG') NOT NULL,
  sequence_number INT UNSIGNED NOT NULL,
  issue_date DATE NOT NULL,
  status ENUM('AGUARDANDO', 'CHAMADA', 'CHAMADA_NOVAMENTE', 'EM_ATENDIMENTO', 'ATENDIDA', 'NAO_COMPARECEU')
    NOT NULL DEFAULT 'AGUARDANDO',
  issued_at DATETIME NOT NULL,
  first_call_at DATETIME NULL,
  second_call_at DATETIME NULL,
  started_at DATETIME NULL,
  finished_at DATETIME NULL,
  call_count INT UNSIGNED NOT NULL DEFAULT 0,
  counter INT UNSIGNED NULL,
  attendant_id CHAR(36) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_tickets_queue (status, type, issued_at),
  INDEX idx_tickets_issue_date (issue_date),
  INDEX idx_tickets_first_call (first_call_at),
  INDEX idx_tickets_attendant (attendant_id, status),
  CONSTRAINT fk_tickets_attendant FOREIGN KEY (attendant_id) REFERENCES users(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS queue_control (
  id TINYINT UNSIGNED PRIMARY KEY,
  last_type ENUM('SP', 'SE', 'SG') NOT NULL DEFAULT 'SG'
) ENGINE=InnoDB;

INSERT INTO queue_control (id, last_type) VALUES (1, 'SG') ON DUPLICATE KEY UPDATE id = VALUES(id);

CREATE TABLE IF NOT EXISTS audit_events (
  id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  ticket_id CHAR(36) NULL,
  actor_user_id CHAR(36) NULL,
  counter INT UNSIGNED NULL,
  action VARCHAR(60) NOT NULL,
  metadata JSON NULL,
  occurred_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
  INDEX idx_audit_occurred_at (occurred_at),
  INDEX idx_audit_ticket (ticket_id),
  CONSTRAINT fk_audit_ticket FOREIGN KEY (ticket_id) REFERENCES tickets(id),
  CONSTRAINT fk_audit_actor FOREIGN KEY (actor_user_id) REFERENCES users(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS appointment_sequence (
  id TINYINT UNSIGNED PRIMARY KEY,
  next_value INT UNSIGNED NOT NULL
) ENGINE=InnoDB;

INSERT INTO appointment_sequence (id, next_value) VALUES (1, 1000) ON DUPLICATE KEY UPDATE id = VALUES(id);

CREATE TABLE IF NOT EXISTS appointments (
  id CHAR(36) PRIMARY KEY,
  ticket_number VARCHAR(20) NOT NULL UNIQUE,
  patient_id CHAR(36) NOT NULL,
  exams JSON NOT NULL,
  desired_date DATE NOT NULL,
  desired_time TIME NOT NULL,
  notes TEXT NULL,
  staff_note TEXT NULL,
  document_path VARCHAR(255) NULL,
  status VARCHAR(40) NOT NULL DEFAULT 'SOLICITADO',
  attendant_id CHAR(36) NULL,
  confirmed_at DATETIME NULL,
  arrived_at DATETIME NULL,
  started_at DATETIME NULL,
  collection_started_at DATETIME NULL,
  collection_finished_at DATETIME NULL,
  finished_at DATETIME NULL,
  exited_at DATETIME NULL,
  created_at DATETIME NOT NULL,
  updated_at DATETIME NOT NULL,
  INDEX idx_appointments_patient (patient_id, created_at),
  INDEX idx_appointments_status (status, arrived_at),
  INDEX idx_appointments_attendant (attendant_id, status),
  CONSTRAINT fk_appointments_patient FOREIGN KEY (patient_id) REFERENCES patients(id),
  CONSTRAINT fk_appointments_attendant FOREIGN KEY (attendant_id) REFERENCES users(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS appointment_events (
  id CHAR(36) PRIMARY KEY,
  appointment_id CHAR(36) NOT NULL,
  actor_user_id CHAR(36) NULL,
  status VARCHAR(40) NOT NULL,
  note TEXT NULL,
  created_at DATETIME(3) NOT NULL,
  INDEX idx_events_appointment (appointment_id, created_at),
  CONSTRAINT fk_events_appointment FOREIGN KEY (appointment_id) REFERENCES appointments(id),
  CONSTRAINT fk_events_actor FOREIGN KEY (actor_user_id) REFERENCES users(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS notifications (
  id CHAR(36) PRIMARY KEY,
  user_id CHAR(36) NOT NULL,
  appointment_id CHAR(36) NULL,
  title VARCHAR(180) NOT NULL,
  message TEXT NOT NULL,
  is_read BOOLEAN NOT NULL DEFAULT FALSE,
  created_at DATETIME(3) NOT NULL,
  INDEX idx_notifications_user (user_id, created_at),
  CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users(id),
  CONSTRAINT fk_notifications_appointment FOREIGN KEY (appointment_id) REFERENCES appointments(id)
) ENGINE=InnoDB;
