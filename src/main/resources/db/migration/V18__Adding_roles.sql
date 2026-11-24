ALTER TABLE profiles
  ADD COLUMN role text NOT NULL DEFAULT 'user'
  CHECK (role IN ('user', 'translator', 'admin'));

-- te promouvoir toi-même
UPDATE profiles SET role = 'admin' WHERE pseudo = 'Augustin Leconte';