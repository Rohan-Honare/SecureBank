import { Component } from 'react';

export default class ErrorBoundary extends Component {
  state = { failed: false };
  static getDerivedStateFromError() { return { failed: true }; }
  render() {
    if (!this.state.failed) return this.props.children;
    return (
      <div className="card mx-auto mt-20 max-w-md text-center">
        <h2 className="text-lg font-bold">Something broke on this page</h2>
        <button className="btn btn-primary mt-4" onClick={() => window.location.assign('/')}>Reload</button>
      </div>
    );
  }
}
