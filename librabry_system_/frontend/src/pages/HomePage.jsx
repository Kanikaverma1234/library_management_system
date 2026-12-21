import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { libraryApi } from '../services/api.js';

export default function HomePage() {
  const [library, setLibrary] = useState(null);
  const [contactUnavailable, setContactUnavailable] = useState(false);

  useEffect(() => {
    let active = true;
    libraryApi.publicDetails()
      .then((details) => { if (active) setLibrary(details); })
      .catch(() => { if (active) setContactUnavailable(true); });
    return () => { active = false; };
  }, []);

  return (
    <div className="public-home">
      <header className="home-header">
        <Link className="home-brand" to="/" aria-label="Supreme Library home">
          <span className="brand-mark">SL</span>
          <span><strong>Supreme Library</strong><small>Learn. Grow. Achieve.</small></span>
        </Link>
        <nav className="home-login-links" aria-label="Sign in">
          <Link className="home-staff-link" to="/login">Staff login</Link>
          <Link className="btn btn-primary" to="/candidate-login">Candidate login</Link>
        </nav>
      </header>

      <main>
        <section className="home-hero">
          <div className="home-hero-copy">
            <span className="home-eyebrow">A QUIET PLACE FOR BIG AMBITIONS</span>
            <h1>Make today a little more <em>brilliant.</em></h1>
            <p>A welcoming study space, a steady routine, and room to focus on the future you are building.</p>
            <div className="home-hero-actions">
              <Link className="btn btn-primary btn-lg" to="/candidate-login">Candidate sign in</Link>
              <a className="home-text-link" href="#library-details">Visit Supreme Library <span aria-hidden="true">↓</span></a>
            </div>
            <blockquote className="home-quote">
              <span aria-hidden="true">“</span>
              <div><p>Every page you study is a step toward the life you imagine.</p><cite>A thought for today</cite></div>
            </blockquote>
          </div>
          <StudyScene />
        </section>

        <section className="home-benefits" aria-label="Why study with us">
          <article><span className="benefit-number">01</span><h2>Find your focus</h2><p>A calm place helps you give your goals the attention they deserve.</p></article>
          <article><span className="benefit-number">02</span><h2>Build your rhythm</h2><p>Small, consistent study sessions can add up to meaningful progress.</p></article>
          <article><span className="benefit-number">03</span><h2>Keep moving forward</h2><p>Show up, stay curious, and take the next step at your own pace.</p></article>
        </section>
      </main>

      <footer className="home-footer" id="library-details">
        <div className="home-footer-brand"><span className="brand-mark">SL</span><div><strong>Supreme Library</strong><p>A space to focus on what comes next.</p></div></div>
        <div className="home-contact">
          <h2>Visit or contact us</h2>
          <p>{library?.address || (contactUnavailable ? 'Library address could not be loaded.' : 'Library address has not been configured yet.')}</p>
          {library?.contactNumber
            ? <a href={`tel:${library.contactNumber}`}>{library.contactNumber}</a>
            : <span>{contactUnavailable ? 'Phone number could not be loaded.' : 'Phone number has not been configured yet.'}</span>}
          {library?.email && <a href={`mailto:${library.email}`}>{library.email}</a>}
          {library?.openingTime && library?.closingTime && <span>Hours: {library.openingTime}–{library.closingTime}</span>}
          {contactUnavailable && <small>Contact details could not be loaded. Please try again later.</small>}
        </div>
        <div className="home-footer-login"><Link to="/login">Staff login</Link><Link to="/candidate-login">Candidate login</Link></div>
        <div className="home-copyright">© {new Date().getFullYear()} Supreme Library</div>
      </footer>
    </div>
  );
}

function StudyScene() {
  return (
    <div className="study-scene" role="img" aria-label="Illustration of students studying together in a library">
      <div className="scene-sun" />
      <div className="scene-window"><span /><span /><span /><span /></div>
      <div className="scene-shelf"><i /><i /><i /><i /><i /><i /><i /><i /></div>
      <svg className="scene-students" viewBox="0 0 640 520" aria-hidden="true">
        <ellipse cx="327" cy="468" rx="253" ry="25" fill="#d9e3d6" />
        <path d="M92 335h457l-35 22H121z" fill="#986745" />
        <path d="M121 356h22v95h-22zm371 0h22v95h-22z" fill="#704d3a" />
        <path d="M206 169c-3-54 35-86 81-82 49 4 65 45 58 99l-20 69-113-10z" fill="#302c35" />
        <ellipse cx="281" cy="180" rx="54" ry="67" fill="#bd7957" />
        <path d="M229 165c8-57 40-72 74-65 25 6 42 23 43 50-30 3-52-16-67-31-11 21-26 35-50 46z" fill="#302c35" />
        <path d="M225 244c27-22 82-26 114 4l29 101H192z" fill="#497c71" />
        <path d="M255 248l28 56 32-56 22 17-44 66-52-63z" fill="#f1d8ae" />
        <path d="M222 272l-44 68 31 16 54-57zm97 13 54 43-18 25-66-38z" fill="#bd7957" />
        <path d="M414 188c4-48 38-75 79-64 39 11 49 47 35 91l-31 50-91-30z" fill="#493a32" />
        <ellipse cx="463" cy="190" rx="48" ry="62" fill="#e1ae79" />
        <path d="M418 180c-3-47 31-72 66-68 30 3 48 24 48 51-33 0-51-13-67-32-8 21-24 38-47 49z" fill="#493a32" />
        <path d="M408 258c25-25 73-28 101-3l29 80H389z" fill="#d08a50" />
        <path d="M439 260l24 49 27-48 19 14-38 55-47-51z" fill="#f5eee0" />
        <path d="M419 280l-50 48 18 20 61-39zm75 5 39 43-21 19-50-39z" fill="#e1ae79" />
        <path d="M247 341h116l46 14-41 38H215z" fill="#fffdf5" />
        <path d="M259 353h73m-67 13h63m65-10h69l26 22h-91z" stroke="#92a5a0" strokeWidth="4" strokeLinecap="round" />
        <path d="M300 392v12m35-12v12m-48 0h61" stroke="#b37c55" strokeWidth="5" strokeLinecap="round" />
        <path d="M161 291c-14-26-8-45 3-58 6 20 15 26 17 42 13-19 27-24 43-24-11 14-19 25-24 40z" fill="#6a9473" />
        <path d="M529 291c12-24 8-42-2-55-8 17-16 24-19 39-12-17-24-22-39-22 11 13 18 24 22 38z" fill="#6a9473" />
      </svg>
      <div className="scene-caption"><span className="scene-caption-dot" />A little progress, every day</div>
    </div>
  );
}
