/**
 * ADOUD Virtual S3 Cloud Platform (Local S3-Compatible HTTP Endpoint)
 * Runs on http://localhost:4566 and speaks AWS S3 REST XML/JSON APIs
 * so the real AWS SDK v2 S3Client in ADOUD connects and audits virtual buckets.
 *
 * Valid Virtual Cloud IDs:
 *   - Access Key ID: virt-adoud-01  (Secret: virt-secret-01)
 *   - Access Key ID: test           (Secret: test)
 */

const http = require('http');
const { URL } = require('url');

const PORT = Number(process.env.VIRTUAL_CLOUD_PORT || 4566);
const VALID_ACCESS_KEYS = new Set(['virt-adoud-01', 'test']);
const NS = 'http://s3.amazonaws.com/doc/2006-03-01/';

const buckets = new Map([
  [
    'adoud-prod-secure-vault',
    {
      name: 'adoud-prod-secure-vault',
      creationDate: '2026-09-15T10:00:00.000Z',
      region: 'us-east-1',
      pab: { blockPublicAcls: true, ignorePublicAcls: true, blockPublicPolicy: true, restrictPublicBuckets: true },
      policy: JSON.stringify({
        Version: '2012-10-17',
        Statement: [
          {
            Sid: 'DenyInsecureTransport',
            Effect: 'Deny',
            Principal: '*',
            Action: 's3:*',
            Resource: ['arn:aws:s3:::adoud-prod-secure-vault/*'],
            Condition: { Bool: { 'aws:SecureTransport': 'false' } },
          },
        ],
      }),
      ownership: 'BucketOwnerEnforced',
      acl: { ownerId: 'virt-owner-01', ownerName: 'virt-adoud-01', grants: [] },
      encryption: { sseAlgorithm: 'AES256', bucketKeyEnabled: true },
      versioning: 'Enabled',
      logging: { targetBucket: 'adoud-central-access-logs', targetPrefix: 'prod-secure-vault/' },
    },
  ],
  [
    'adoud-central-access-logs',
    {
      name: 'adoud-central-access-logs',
      creationDate: '2026-08-01T08:30:00.000Z',
      region: 'us-east-1',
      pab: { blockPublicAcls: true, ignorePublicAcls: true, blockPublicPolicy: true, restrictPublicBuckets: true },
      policy: null,
      ownership: 'BucketOwnerPreferred',
      acl: {
        ownerId: 'virt-owner-01',
        ownerName: 'virt-adoud-01',
        grants: [
          { type: 'CanonicalUser', id: 'virt-owner-01', displayName: 'virt-adoud-01', permission: 'FULL_CONTROL' },
          { type: 'Group', uri: 'http://acs.amazonaws.com/groups/s3/LogDelivery', permission: 'WRITE' },
        ],
      },
      encryption: { sseAlgorithm: 'AES256', bucketKeyEnabled: true },
      versioning: 'Enabled',
      logging: { targetBucket: 'adoud-central-access-logs', targetPrefix: 'self-logs/' },
    },
  ],
  [
    'adoud-public-web-assets',
    {
      name: 'adoud-public-web-assets',
      creationDate: '2026-10-12T14:20:00.000Z',
      region: 'us-east-1',
      pab: { blockPublicAcls: false, ignorePublicAcls: false, blockPublicPolicy: false, restrictPublicBuckets: false },
      policy: JSON.stringify({
        Version: '2012-10-17',
        Statement: [
          {
            Sid: 'PublicReadAndWriteRisk',
            Effect: 'Allow',
            Principal: '*',
            Action: ['s3:GetObject', 's3:PutObject'],
            Resource: 'arn:aws:s3:::adoud-public-web-assets/*',
          },
        ],
      }),
      ownership: 'ObjectWriter',
      acl: {
        ownerId: 'virt-owner-01',
        ownerName: 'virt-adoud-01',
        grants: [
          { type: 'CanonicalUser', id: 'virt-owner-01', displayName: 'virt-adoud-01', permission: 'FULL_CONTROL' },
        ],
      },
      encryption: null,
      versioning: null,
      logging: null,
    },
  ],
  [
    'adoud-legacy-uploads',
    {
      name: 'adoud-legacy-uploads',
      creationDate: '2026-07-04T09:15:00.000Z',
      region: 'us-east-1',
      pab: null,
      policy: null,
      ownership: 'ObjectWriter',
      acl: {
        ownerId: 'virt-owner-01',
        ownerName: 'virt-adoud-01',
        grants: [
          { type: 'CanonicalUser', id: 'virt-owner-01', displayName: 'virt-adoud-01', permission: 'FULL_CONTROL' },
          { type: 'Group', uri: 'http://acs.amazonaws.com/groups/global/AllUsers', permission: 'READ' },
        ],
      },
      encryption: { sseAlgorithm: 'AES256', bucketKeyEnabled: false },
      versioning: 'Suspended',
      logging: null,
    },
  ],
  [
    'adoud-analytics-staging',
    {
      name: 'adoud-analytics-staging',
      creationDate: '2026-11-01T11:45:00.000Z',
      region: 'us-east-1',
      pab: { blockPublicAcls: true, ignorePublicAcls: true, blockPublicPolicy: false, restrictPublicBuckets: true },
      policy: JSON.stringify({
        Version: '2012-10-17',
        Statement: [
          {
            Sid: 'OverlyBroadAdminPolicy',
            Effect: 'Allow',
            Principal: { AWS: 'arn:aws:iam::123456789012:root' },
            Action: 's3:*',
            Resource: ['arn:aws:s3:::adoud-analytics-staging', 'arn:aws:s3:::adoud-analytics-staging/*'],
          },
        ],
      }),
      ownership: 'BucketOwnerPreferred',
      acl: {
        ownerId: 'virt-owner-01',
        ownerName: 'virt-adoud-01',
        grants: [
          { type: 'CanonicalUser', id: 'virt-owner-01', displayName: 'virt-adoud-01', permission: 'FULL_CONTROL' },
        ],
      },
      encryption: { sseAlgorithm: 'AES256', bucketKeyEnabled: true },
      versioning: 'Enabled',
      logging: null,
    },
  ],
]);

function sendXml(res, status, xml) {
  res.writeHead(status, { 'Content-Type': 'application/xml' });
  res.end(`<?xml version="1.0" encoding="UTF-8"?>\n${xml}`);
}

function sendError(res, status, code, message) {
  sendXml(
    res,
    status,
    `<Error><Code>${code}</Code><Message>${escapeXml(message)}</Message></Error>`
  );
}

function escapeXml(str) {
  return String(str || '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;');
}

function extractAccessKey(req) {
  const auth = req.headers['authorization'] || '';
  const match = auth.match(/Credential=([^/,\s]+)/);
  return match ? match[1] : null;
}

const server = http.createServer((req, res) => {
  const parsed = new URL(req.url, `http://localhost:${PORT}`);
  const amzTarget = req.headers['x-amz-target'] || '';

  // CloudTrail LookupEvents support (AWS JSON 1.1 protocol)
  if (req.method === 'POST' && amzTarget.includes('LookupEvents')) {
    const now = Math.floor(Date.now() / 1000);
    const events = [
      {
        EventId: 'ct-virt-001',
        EventName: 'ConsoleLogin',
        EventTime: now - 300,
        Username: 'root',
        EventSource: 'signin.amazonaws.com',
        CloudTrailEvent: JSON.stringify({
          eventVersion: '1.08',
          eventID: 'ct-virt-001',
          eventType: 'AwsConsoleSignIn',
          recipientAccountId: '000000000000',
          userIdentity: { type: 'Root', principalId: '000000000000', arn: 'arn:aws:iam::000000000000:root', accountId: '000000000000', userName: 'root' },
          eventTime: new Date((now - 300) * 1000).toISOString(),
          eventSource: 'signin.amazonaws.com',
          eventName: 'ConsoleLogin',
          awsRegion: 'us-east-1',
          sourceIPAddress: '203.0.113.45',
          responseElements: { ConsoleLogin: 'Failure' },
          errorCode: 'AccessDenied',
          errorMessage: 'Failed authentication',
        }),
      },
      {
        EventId: 'ct-virt-002',
        EventName: 'ConsoleLogin',
        EventTime: now - 240,
        Username: 'root',
        EventSource: 'signin.amazonaws.com',
        CloudTrailEvent: JSON.stringify({
          eventVersion: '1.08',
          eventID: 'ct-virt-002',
          eventType: 'AwsConsoleSignIn',
          recipientAccountId: '000000000000',
          userIdentity: { type: 'Root', principalId: '000000000000', arn: 'arn:aws:iam::000000000000:root', accountId: '000000000000', userName: 'root' },
          eventTime: new Date((now - 240) * 1000).toISOString(),
          eventSource: 'signin.amazonaws.com',
          eventName: 'ConsoleLogin',
          awsRegion: 'us-east-1',
          sourceIPAddress: '203.0.113.45',
          responseElements: { ConsoleLogin: 'Success' },
        }),
      },
      {
        EventId: 'ct-virt-003',
        EventName: 'PutBucketPolicy',
        EventTime: now - 180,
        Username: 'dev-deployer',
        EventSource: 's3.amazonaws.com',
        CloudTrailEvent: JSON.stringify({
          eventVersion: '1.08',
          eventID: 'ct-virt-003',
          eventType: 'AwsApiCall',
          recipientAccountId: '000000000000',
          userIdentity: { type: 'IAMUser', principalId: 'AIDAEXAMPLE01', arn: 'arn:aws:iam::000000000000:user/dev-deployer', userName: 'dev-deployer', accountId: '000000000000' },
          eventTime: new Date((now - 180) * 1000).toISOString(),
          eventSource: 's3.amazonaws.com',
          eventName: 'PutBucketPolicy',
          awsRegion: 'us-east-1',
          sourceIPAddress: '198.51.100.22',
          requestParameters: { bucketName: 'adoud-public-web-assets' },
        }),
      },
      {
        EventId: 'ct-virt-004',
        EventName: 'CreateAccessKey',
        EventTime: now - 120,
        Username: 'iam-admin',
        EventSource: 'iam.amazonaws.com',
        CloudTrailEvent: JSON.stringify({
          eventVersion: '1.08',
          eventID: 'ct-virt-004',
          eventType: 'AwsApiCall',
          recipientAccountId: '000000000000',
          userIdentity: { type: 'IAMUser', principalId: 'AIDAEXAMPLE02', arn: 'arn:aws:iam::000000000000:user/iam-admin', userName: 'iam-admin', accountId: '000000000000' },
          eventTime: new Date((now - 120) * 1000).toISOString(),
          eventSource: 'iam.amazonaws.com',
          eventName: 'CreateAccessKey',
          awsRegion: 'us-east-1',
          sourceIPAddress: '198.51.100.14',
        }),
      },
    ];
    res.writeHead(200, { 'Content-Type': 'application/x-amz-json-1.1' });
    res.end(JSON.stringify({ Events: events }));
    return;
  }

  // Health endpoint (compatible with LocalStack health check)
  if (parsed.pathname === '/_localstack/health' || parsed.pathname === '/health') {
    res.writeHead(200, { 'Content-Type': 'application/json' });
    res.end(JSON.stringify({ services: { s3: 'running' }, edition: 'adoud-virtual-cloud' }));
    return;
  }

  const accessKey = extractAccessKey(req);
  if (accessKey && !VALID_ACCESS_KEYS.has(accessKey)) {
    sendError(res, 403, 'InvalidAccessKeyId', `The Virtual Cloud Access Key Id '${accessKey}' does not exist.`);
    return;
  }

  const pathParts = parsed.pathname.split('/').filter(Boolean);
  const query = parsed.searchParams;

  // ListBuckets: GET /
  if (req.method === 'GET' && pathParts.length === 0) {
    const items = Array.from(buckets.values())
      .map((b) => `<Bucket><Name>${escapeXml(b.name)}</Name><CreationDate>${b.creationDate}</CreationDate></Bucket>`)
      .join('');
    sendXml(
      res,
      200,
      `<ListAllMyBucketsResult xmlns="${NS}"><Owner><ID>virt-owner-01</ID><DisplayName>virt-adoud-01</DisplayName></Owner><Buckets>${items}</Buckets></ListAllMyBucketsResult>`
    );
    return;
  }

  const bucketName = decodeURIComponent(pathParts[0]);
  const bucket = buckets.get(bucketName);
  if (!bucket) {
    sendError(res, 404, 'NoSuchBucket', `The specified bucket '${bucketName}' does not exist.`);
    return;
  }

  if (req.method === 'GET') {
    if (query.has('location')) {
      sendXml(res, 200, `<LocationConstraint xmlns="${NS}">${escapeXml(bucket.region)}</LocationConstraint>`);
      return;
    }

    if (query.has('publicAccessBlock')) {
      if (!bucket.pab) {
        sendError(res, 404, 'NoSuchPublicAccessBlockConfiguration', 'The public access block configuration was not found');
        return;
      }
      sendXml(
        res,
        200,
        `<PublicAccessBlockConfiguration xmlns="${NS}">` +
          `<BlockPublicAcls>${bucket.pab.blockPublicAcls}</BlockPublicAcls>` +
          `<IgnorePublicAcls>${bucket.pab.ignorePublicAcls}</IgnorePublicAcls>` +
          `<BlockPublicPolicy>${bucket.pab.blockPublicPolicy}</BlockPublicPolicy>` +
          `<RestrictPublicBuckets>${bucket.pab.restrictPublicBuckets}</RestrictPublicBuckets>` +
          `</PublicAccessBlockConfiguration>`
      );
      return;
    }

    if (query.has('policy')) {
      if (!bucket.policy) {
        sendError(res, 404, 'NoSuchBucketPolicy', 'The bucket policy does not exist');
        return;
      }
      res.writeHead(200, { 'Content-Type': 'application/json' });
      res.end(bucket.policy);
      return;
    }

    if (query.has('ownershipControls')) {
      if (!bucket.ownership) {
        sendError(res, 404, 'OwnershipControlsNotFoundError', 'The ownership controls were not found');
        return;
      }
      sendXml(
        res,
        200,
        `<OwnershipControls xmlns="${NS}"><Rule><ObjectOwnership>${escapeXml(bucket.ownership)}</ObjectOwnership></Rule></OwnershipControls>`
      );
      return;
    }

    if (query.has('acl')) {
      const grantsXml = (bucket.acl?.grants || [])
        .map((g) => {
          const grantee =
            g.type === 'Group'
              ? `<Grantee xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:type="Group"><URI>${escapeXml(g.uri)}</URI></Grantee>`
              : `<Grantee xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:type="CanonicalUser"><ID>${escapeXml(g.id)}</ID><DisplayName>${escapeXml(g.displayName)}</DisplayName></Grantee>`;
          return `<Grant>${grantee}<Permission>${escapeXml(g.permission)}</Permission></Grant>`;
        })
        .join('');
      sendXml(
        res,
        200,
        `<AccessControlPolicy xmlns="${NS}"><Owner><ID>${escapeXml(bucket.acl.ownerId)}</ID><DisplayName>${escapeXml(bucket.acl.ownerName)}</DisplayName></Owner><AccessControlList>${grantsXml}</AccessControlList></AccessControlPolicy>`
      );
      return;
    }

    if (query.has('encryption')) {
      if (!bucket.encryption) {
        sendError(res, 404, 'ServerSideEncryptionConfigurationNotFoundError', 'The server side encryption configuration was not found');
        return;
      }
      sendXml(
        res,
        200,
        `<ServerSideEncryptionConfiguration xmlns="${NS}"><Rule><ApplyServerSideEncryptionByDefault><SSEAlgorithm>${escapeXml(bucket.encryption.sseAlgorithm)}</SSEAlgorithm></ApplyServerSideEncryptionByDefault><BucketKeyEnabled>${Boolean(bucket.encryption.bucketKeyEnabled)}</BucketKeyEnabled></Rule></ServerSideEncryptionConfiguration>`
      );
      return;
    }

    if (query.has('versioning')) {
      const statusXml = bucket.versioning ? `<Status>${escapeXml(bucket.versioning)}</Status>` : '';
      sendXml(res, 200, `<VersioningConfiguration xmlns="${NS}">${statusXml}</VersioningConfiguration>`);
      return;
    }

    if (query.has('logging')) {
      const logXml = bucket.logging
        ? `<LoggingEnabled><TargetBucket>${escapeXml(bucket.logging.targetBucket)}</TargetBucket><TargetPrefix>${escapeXml(bucket.logging.targetPrefix)}</TargetPrefix></LoggingEnabled>`
        : '';
      sendXml(res, 200, `<BucketLoggingStatus xmlns="${NS}">${logXml}</BucketLoggingStatus>`);
      return;
    }
  }

  sendError(res, 400, 'InvalidRequest', `Unsupported S3 operation: ${req.method} ${req.url}`);
});

server.listen(PORT, '127.0.0.1', () => {
  console.log(`[ADOUD Virtual Cloud] S3-compatible server listening on http://127.0.0.1:${PORT}`);
  console.log(`[ADOUD Virtual Cloud] Valid Login IDs: virt-adoud-01 (secret: virt-secret-01) or test (secret: test)`);
});
