"""HTTPS transport for the publisher. Never forward a token to a redirect target."""
from urllib.error import HTTPError
from urllib.parse import urlsplit
from urllib.request import HTTPRedirectHandler, build_opener


class SameOriginRedirect(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        target = urlsplit(newurl)
        if target.scheme != "https" or target.netloc != req.host:
            raise HTTPError(req.full_url, code, "Refusing cross-origin redirect", headers, fp)
        return super().redirect_request(req, fp, code, msg, headers, newurl)


def open_api(request, *, timeout):
    if request.type != "https" or request.host not in {
            "api.modrinth.com", "minecraft.curseforge.com", "api.cfwidget.com"}:
        raise ValueError("Unexpected publisher endpoint")
    return build_opener(SameOriginRedirect()).open(request, timeout=timeout)
