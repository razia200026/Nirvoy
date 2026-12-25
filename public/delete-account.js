// Deletes an account and its data, in the same order as the app: shared locations, details, then the login.
(() => {
    const TEXTS = {
        en: {
            wrong: 'The email address or password is wrong.', offline: 'No connection. Check your internet and try again.',
            many: 'Too many attempts. Wait a few minutes and try again.', failed: 'That did not work. Please try again.',
            none: 'There is no Nirvoy account for this Google account.', email: 'Enter your email address first.',
            sent: 'If there is an account for this address, an email with a link is on its way.',
            deleting: 'Deleting…', done: 'Your account and all its data have been deleted.'
        },
        bn: {
            wrong: 'ইমেইল বা পাসওয়ার্ড ভুল।', offline: 'সংযোগ নেই। ইন্টারনেট দেখে আবার চেষ্টা করুন।',
            many: 'অনেকবার চেষ্টা হয়েছে। কয়েক মিনিট পর আবার চেষ্টা করুন।', failed: 'কাজ হয়নি। আবার চেষ্টা করুন।',
            none: 'এই Google অ্যাকাউন্টের কোনো নির্ভয় অ্যাকাউন্ট নেই।', email: 'আগে আপনার ইমেইল লিখুন।',
            sent: 'এই ঠিকানার অ্যাকাউন্ট থাকলে লিংকসহ একটি ইমেইল পাঠানো হয়েছে।',
            deleting: 'মোছা হচ্ছে…', done: 'আপনার অ্যাকাউন্ট ও এর সব তথ্য মুছে গেছে।'
        }
    };
    const REASONS = {
        'auth/network-request-failed': 'offline', 'auth/too-many-requests': 'many', 'auth/popup-closed-by-user': null,
        'auth/cancelled-popup-request': null, 'auth/invalid-email': 'wrong', 'auth/user-not-found': 'wrong',
        'auth/wrong-password': 'wrong', 'auth/invalid-credential': 'wrong', 'auth/invalid-login-credentials': 'wrong'
    };
    const $ = id => document.getElementById(id);

    function say(key, kind = '') {
        $('message').className = kind;
        $('message').textContent = key ? TEXTS[document.documentElement.lang][key] : '';
    }

    function fail(error) {
        console.warn(error.code || error.message);
        const reason = error.code in REASONS ? REASONS[error.code] : 'failed';
        say(reason, 'error');
    }

    /** One thing at a time: nothing can be pressed until it has ended. */
    async function run(work) {
        const buttons = document.querySelectorAll('.card button');
        buttons.forEach(button => { button.disabled = true; });
        say(null);
        try { await work(); } catch (error) { fail(error); }
        buttons.forEach(button => { button.disabled = false; });
    }

    function show(user) {
        $('login').hidden = !!user;
        $('confirm').hidden = !user;
        document.querySelectorAll('.who').forEach(e => { e.textContent = user ? user.email : ''; });
        $('password').value = '';
    }

    if (!window.firebase || !firebase.auth || !firebase.database) {
        say('offline', 'error');
        return;
    }
    firebase.initializeApp({
        apiKey: 'AIzaSyA6hCn0DzkttyX2JPaRFmPxELrKukxDXFU',
        authDomain: 'nirvoy-app.firebaseapp.com',
        databaseURL: 'https://nirvoy-app-default-rtdb.asia-southeast1.firebasedatabase.app',
        projectId: 'nirvoy-app',
        appId: '1:676749060052:web:8acd248d133527cd43d841'
    });
    const auth = firebase.auth(), database = firebase.database();
    const ready = auth.setPersistence(firebase.auth.Auth.Persistence.NONE); // Nothing stays in this browser.

    $('login').addEventListener('submit', event => {
        event.preventDefault();
        run(async () => {
            await ready;
            show((await auth.signInWithEmailAndPassword($('email').value.trim(), $('password').value)).user);
        });
    });

    $('google').addEventListener('click', () => run(async () => {
        const result = await auth.signInWithPopup(new firebase.auth.GoogleAuthProvider());
        if (result.additionalUserInfo.isNewUser) { // Logging in has only just created it.
            await result.user.delete();
            say('none', 'error');
        } else {
            show(result.user);
        }
    }));

    $('forgot').addEventListener('click', () => run(async () => {
        const email = $('email').value.trim();
        if (!email) {
            say('email', 'error');
            $('email').focus();
            return;
        }
        auth.languageCode = document.documentElement.lang;
        try {
            await auth.sendPasswordResetEmail(email);
        } catch (error) {
            if (error.code !== 'auth/user-not-found') throw error; // Does not tell strangers who has an account.
        }
        say('sent');
    }));

    $('cancel').addEventListener('click', () => run(async () => {
        await auth.signOut();
        show(null);
    }));

    $('delete').addEventListener('click', () => run(async () => {
        const user = auth.currentUser;
        say('deleting');
        const sessions = await database.ref('LiveLocations').orderByChild('userId').equalTo(user.uid).get();
        const gone = {};
        sessions.forEach(session => { gone['LiveLocations/' + session.key] = null; });
        for (let place = 0; place < 10; place++) gone[`LivePages/${user.uid}/p${place}`] = null;
        await database.ref().update(gone);
        await database.ref('Users/' + user.uid).remove();
        await user.delete();
        show(null);
        $('login').hidden = true;
        say('done', 'ok');
    }));
})();
