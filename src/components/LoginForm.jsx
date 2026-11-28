export default function LoginForm({ username, setUsername, password, setPassword, onSubmit, busy }) {
  return (
    <form
      autoComplete="on"
      onSubmit={(event) => {
        event.preventDefault();
        if (!busy) onSubmit();
      }}
    >
      <div className="form-group">
        <input
          type="text"
          id="username"
          name="username"
          placeholder=" "
          autoComplete="username"
          value={username}
          onChange={(event) => setUsername(event.target.value)}
        />
        <label htmlFor="username">Identifiant ÉcoleDirecte</label>
      </div>

      <div className="form-group">
        <input
          type="password"
          id="password"
          name="password"
          placeholder=" "
          autoComplete="current-password"
          value={password}
          onChange={(event) => setPassword(event.target.value)}
        />
        <label htmlFor="password">Mot de passe</label>
      </div>

      <button type="submit" className="main-btn" disabled={busy}>
        Connectez vous
      </button>
    </form>
  );
}
