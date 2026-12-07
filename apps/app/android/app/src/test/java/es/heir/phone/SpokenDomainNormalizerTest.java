package es.heir.phone;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public final class SpokenDomainNormalizerTest {
    @Test
    public void rejoinsSplitSpokenDomains() {
        assertEquals("heir.ai", SpokenDomainNormalizer.normalize("heir. AI"));
        assertEquals("heir.ai.", SpokenDomainNormalizer.normalize("heir. AI."));
        assertEquals(
            "Can you open heir.ai in the browser, please?",
            SpokenDomainNormalizer.normalize("Can you open heir. AI in the browser, please?")
        );
        assertEquals(
            "Can you open heir.ai, please?",
            SpokenDomainNormalizer.normalize("Can you open heir. AI, please?")
        );
        assertEquals("Go to heir.ai", SpokenDomainNormalizer.normalize("Go to heir. AI"));
        assertEquals("Visit example.com", SpokenDomainNormalizer.normalize("Visit example. com"));
        assertEquals("Open example.com", SpokenDomainNormalizer.normalize("Open example. Com"));
        assertEquals("Open example.com", SpokenDomainNormalizer.normalize("Open example. COM"));
        assertEquals("Check docs.github.io", SpokenDomainNormalizer.normalize("Check docs.github. io"));
        assertEquals("Open www.heir.ai", SpokenDomainNormalizer.normalize("Open www. heir. AI"));
        assertEquals("Open https://heir.ai", SpokenDomainNormalizer.normalize("Open https://heir. AI"));
        assertEquals("Email alice@heir.ai", SpokenDomainNormalizer.normalize("Email alice@heir. AI"));
        assertEquals("Visit bbc.co.uk", SpokenDomainNormalizer.normalize("Visit bbc. co. uk"));
        assertEquals("Open bbc.co.uk", SpokenDomainNormalizer.normalize("Open bbc. Co. UK"));
        assertEquals("Open heir.ai/docs", SpokenDomainNormalizer.normalize("Open heir. AI/docs"));
        assertEquals("Send Bob heir.ai", SpokenDomainNormalizer.normalize("Send Bob heir. AI"));
        assertEquals("Try heir.ai", SpokenDomainNormalizer.normalize("Try heir. ai"));
        assertEquals("Check site.dev", SpokenDomainNormalizer.normalize("Check site. dev"));
        assertEquals("Open x.com", SpokenDomainNormalizer.normalize("Open x. com"));
        assertEquals(
            "Compare example.com and heir.ai",
            SpokenDomainNormalizer.normalize("Compare example. com and heir. AI")
        );
    }

    @Test
    public void preservesNormalTwoSentenceProseAndAbbreviations() {
        String[] unchanged = new String[] {
            "",
            "Hello world",
            "I went home. A dog barked.",
            "Yes. It works.",
            "Good morning. AI is changing everything.",
            "I finished the report. AI helped me write it.",
            "We built Heir. AI runs locally.",
            "Tell me about robotics. AI has improved a lot.",
            "I like robotics. AI and ML are cool.",
            "We study robotics. AI, ML, and math.",
            "Check the site. AI will summarize it.",
            "Open the door. AI is listening.",
            "Open Maps. AI, help me.",
            "Open Settings. AI, help me.",
            "Yes. AI.",
            "Hello. AI.",
            "Step 1. AI is ready.",
            "Release v1.2. AI works.",
            "U.S. AI policy",
            "Use a tool, e.g. app or web.",
            "Dr. AI is fictional.",
            "It works. In fact, yes.",
            "I tried. So what?",
            "Done. No problem.",
            "Nice. Fun times!",
            "We shipped. App crashed.",
            "Revenue rose. Net profit grew.",
            "I checked the docs. Org chart updated.",
            "Visit placeholder.heir.es. It works.",
            "Visit https://placeholder.heir.es. It works.",
            "Email alice@placeholder.heir.es. In fact, send it now.",
            "See placeholder.heir.es. AI is amazing.",
            "Open example.com. So fast!",
            "Open example.com. Me too.",
            "I used Node.js. It works.",
            "Open README.md. It explains setup.",
            "I like Node.js. AI rocks.",
            "heir.\nAI",
            "placeholder.heir.es",
        };
        for (String sample : unchanged) {
            assertEquals(sample, SpokenDomainNormalizer.normalize(sample));
        }
    }
}
