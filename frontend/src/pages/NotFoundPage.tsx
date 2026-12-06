import { Link } from 'react-router-dom';
import { Button } from '@/components/ui/button';

export function NotFoundPage() {
  return (
    <div className="flex min-h-screen flex-col items-center justify-center gap-4 bg-background">
      <h1 className="text-4xl font-semibold">404</h1>
      <p className="text-muted-foreground">This page does not exist.</p>
      <Button onClick={() => window.history.back()} variant="outline">
        Go back
      </Button>
      <Link to="/dashboard" className="text-sm text-primary hover:underline">
        To dashboard
      </Link>
    </div>
  );
}
