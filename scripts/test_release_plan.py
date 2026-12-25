import json
import unittest
from release_plan import ASSETS, ReleaseError, check, create_exact_tag, resolve

SHA = 'a' * 40
OTHER = 'b' * 40
GRADLE = 'versionCode = 97\nversionName = "0.5.91"\n'
MARKER = '{"tag":"v0.5.91","versionCode":97}'
TAG = 'v0.5.91'


class FakeApi:
    def __init__(self, tag=None, release=None):
        self.tag = tag
        self.release = release
        self.writes = []

    def request(self, method, path, data=None):
        if method == 'POST':
            self.writes.append((path, data))
            self.tag = {'object': {'type':'commit', 'sha':data['sha']}}
            return 201, {}
        if path.startswith('/git/ref/tags/'):
            return (200, self.tag) if self.tag else (404,None)
        if path.startswith('/git/tags/'):
            return 200, {'object': {'type':'commit', 'sha':SHA}}
        if path.startswith('/releases/tags/'):
            return (200,self.release) if self.release and not self.release.get('draft') else (404,None)
        if path.startswith('/releases?'):
            return 200, [self.release] if self.release else []
        raise AssertionError(path)


def tag(sha=SHA, kind='commit'):
    return {'object': {'type':kind,'sha':sha}}


def complete_release():
    return {'tag_name':TAG,'draft':False,'assets':[{'name':name,'state':'uploaded','size':1000} for name in ASSETS]}


class PlanTests(unittest.TestCase):
    def test_main_marker_and_normal_tag_are_exact(self):
        self.assertEqual(resolve('push','refs/heads/main',GRADLE,MARKER)['allow_create'],'true')
        self.assertEqual(resolve('push','refs/tags/'+TAG,GRADLE,None)['allow_create'],'false')

    def test_other_branch_event_or_mismatched_marker_fail(self):
        for event,ref,marker in [
            ('pull_request','refs/heads/main',MARKER), ('push','refs/heads/develop',MARKER),
            ('push','refs/tags/v0.5.90',MARKER), ('push','refs/heads/main',None),
            ('push','refs/heads/main','{"tag":"v0.5.90","versionCode":97}'),
            ('push','refs/heads/main','{"tag":"v0.5.91","versionCode":96}'),
            ('push','refs/heads/main','{"tag":"v0.5.90","tag":"v0.5.91","versionCode":97}'),
        ]:
            with self.subTest(ref=ref,marker=marker), self.assertRaises(ReleaseError):
                resolve(event,ref,GRADLE,marker)

    def test_preflight_never_creates_and_tag_only_after_release_gate(self):
        api=FakeApi()
        self.assertFalse(check(api,TAG,SHA,True)); self.assertEqual(api.writes,[])
        self.assertFalse(create_exact_tag(api,TAG,SHA,True)); self.assertEqual(api.writes,[('/git/refs',{'ref':'refs/tags/'+TAG,'sha':SHA})])
        self.assertFalse(create_exact_tag(api,TAG,SHA,True)); self.assertEqual(len(api.writes),1)

    def test_wrong_tag_never_overwrites(self):
        api=FakeApi(tag(OTHER))
        with self.assertRaises(ReleaseError): create_exact_tag(api,TAG,SHA,True)
        self.assertEqual(api.writes,[])

    def test_tag_event_requires_existing_tag_but_annotated_is_supported(self):
        with self.assertRaises(ReleaseError): check(FakeApi(),TAG,SHA,False)
        self.assertFalse(check(FakeApi(tag(OTHER,'tag')),TAG,SHA,False))

    def test_completed_release_skips_but_incomplete_draft_or_wrong_ref_stop(self):
        api=FakeApi(tag(),complete_release()); self.assertTrue(create_exact_tag(api,TAG,SHA,True)); self.assertEqual(api.writes,[])
        for release in [{'tag_name':TAG,'draft':False,'assets':[]}, {'tag_name':TAG,'draft':True,'assets':[]}]:
            api=FakeApi(tag(),release)
            with self.assertRaises(ReleaseError): create_exact_tag(api,TAG,SHA,True)
            self.assertEqual(api.writes,[])
        with self.assertRaises(ReleaseError): check(FakeApi(None,complete_release()),TAG,SHA,True)

if __name__ == '__main__': unittest.main()
