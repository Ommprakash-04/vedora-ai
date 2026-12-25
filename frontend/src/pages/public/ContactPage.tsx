import React, { useState } from 'react';
import { CheckCircle2, Mail, Send } from 'lucide-react';
import { Navbar } from '../../components/Navbar';
import { Footer } from '../../components/Footer';
import { apiRequest } from '../../lib/apiClient';
import { useToast } from '../../context/ToastContext';

export const ContactPage: React.FC = () => {
  const { showToast } = useToast();
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [subject, setSubject] = useState('');
  const [message, setMessage] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [ticketId, setTicketId] = useState<string | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      const res = await apiRequest<{ ticketId: string }>('/public/contact', {
        method: 'POST',
        auth: false,
        body: JSON.stringify({ name, email, subject, message }),
      });
      setTicketId(res.data.ticketId);
      showToast('success', 'Message received', `Reference ticket: ${res.data.ticketId}`);
      setName('');
      setEmail('');
      setSubject('');
      setMessage('');
    } catch (err) {
      showToast('error', 'Failed to send message', err instanceof Error ? err.message : undefined);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="min-h-screen bg-[#09090F] text-[#F8FAFC]">
      <Navbar />
      <main className="mx-auto max-w-3xl px-4 py-16 sm:px-6 lg:px-8">
        <div className="text-center">
          <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl bg-[#9333EA]/20 text-[#C084FC]">
            <Mail className="h-6 w-6" />
          </div>
          <h1 className="mt-4 font-display text-4xl font-bold">Contact VIDORA AI</h1>
          <p className="mt-2 text-sm text-[#A1A1AA]">
            Questions about AI provider setup, quota increases, or enterprise self-hosting? Send us a message.
          </p>
        </div>

        <div className="vidora-card mt-10 rounded-3xl p-6 sm:p-8">
          {ticketId ? (
            <div className="py-8 text-center">
              <CheckCircle2 className="mx-auto h-12 w-12 text-emerald-400" />
              <h2 className="mt-4 font-display text-2xl font-bold">Inquiry Logged</h2>
              <p className="mt-2 text-sm text-[#A1A1AA]">
                Your reference ticket is <span className="font-mono font-semibold text-[#C084FC]">{ticketId}</span>.
              </p>
              <button
                onClick={() => setTicketId(null)}
                className="vidora-btn-primary mt-6 rounded-xl px-5 py-2.5 text-sm font-semibold"
              >
                Send Another Message
              </button>
            </div>
          ) : (
            <form onSubmit={handleSubmit} className="space-y-4">
              <div className="grid gap-4 sm:grid-cols-2">
                <div>
                  <label className="mb-1.5 block text-xs font-medium text-[#A1A1AA]">Your Name</label>
                  <input
                    type="text"
                    required
                    minLength={2}
                    value={name}
                    onChange={(e) => setName(e.target.value)}
                    placeholder="Alex Rivera"
                    className="w-full rounded-xl border border-white/10 bg-[#09090F] px-3.5 py-2.5 text-sm text-[#F8FAFC] focus:border-[#C084FC] focus:outline-none"
                  />
                </div>
                <div>
                  <label className="mb-1.5 block text-xs font-medium text-[#A1A1AA]">Email Address</label>
                  <input
                    type="email"
                    required
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    placeholder="alex@studio.io"
                    className="w-full rounded-xl border border-white/10 bg-[#09090F] px-3.5 py-2.5 text-sm text-[#F8FAFC] focus:border-[#C084FC] focus:outline-none"
                  />
                </div>
              </div>

              <div>
                <label className="mb-1.5 block text-xs font-medium text-[#A1A1AA]">Subject</label>
                <input
                  type="text"
                  required
                  minLength={3}
                  value={subject}
                  onChange={(e) => setSubject(e.target.value)}
                  placeholder="Self-hosted inference setup or quota request"
                  className="w-full rounded-xl border border-white/10 bg-[#09090F] px-3.5 py-2.5 text-sm text-[#F8FAFC] focus:border-[#C084FC] focus:outline-none"
                />
              </div>

              <div>
                <label className="mb-1.5 block text-xs font-medium text-[#A1A1AA]">Message</label>
                <textarea
                  required
                  minLength={10}
                  rows={5}
                  value={message}
                  onChange={(e) => setMessage(e.target.value)}
                  placeholder="Tell us how we can help..."
                  className="w-full rounded-xl border border-white/10 bg-[#09090F] px-3.5 py-2.5 text-sm text-[#F8FAFC] focus:border-[#C084FC] focus:outline-none"
                />
              </div>

              <button
                type="submit"
                disabled={submitting}
                className="vidora-btn-primary inline-flex w-full items-center justify-center gap-2 rounded-xl px-5 py-3 text-sm font-semibold"
              >
                <Send className="h-4 w-4" />
                {submitting ? 'Sending...' : 'Send Message'}
              </button>
            </form>
          )}
        </div>
      </main>
      <Footer />
    </div>
  );
};
