# A page that is not the site it seems

When a page asks for a sign-in and its address is not a site the owner saved
in the vault, Heir says so, and offers to close it.

## Story: Close a page that is not the saved site

> As the owner, I want to be told when a sign-in page is not the site I
> saved, and to close it in one tap, so that I do not hand my password to a
> copy.

### A sign-in page whose address matches no saved site is named as not the saved one, and nothing is typed into it

Heir says that the page is not the saved site. It does not say the page is
a scam.

```quint
type Site = Known | Unknown | Lookalike
type Page = { asksSignIn: bool, site: Site }

pure def warn(p: Page): bool = p.asksSignIn and p.site != Known

pure def mayFill(p: Page): bool = p.site == Known

pure def lawNothingIsTypedOnAnUnknownSite(site: Site, asks: bool): bool =
  (site != Known) implies not(mayFill({ asksSignIn: asks, site: site }))
```

### Closing the page is the owner's tap, and the agent's reading of a page never closes it alone

```quint
type Who = Owner | Agent

pure def canClosePage(by: Who): bool = by == Owner

pure def lawTheAgentDoesNotCloseAlone(by: Who): bool = canClosePage(by) implies by == Owner
```
